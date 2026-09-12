package com.scorm.elevate.service.assignmentService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.dtos.assignment.*;
import com.scorm.elevate.entity.assignment.Assignment;
import com.scorm.elevate.entity.assignment.AssignmentSubmission;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.AssignmentSubmissionStatus;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.assignmentRepository.AssignmentRepository;
import com.scorm.elevate.repository.assignmentRepository.AssignmentSubmissionRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssignmentService {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private final com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository courseAssignmentRepository;
	private final AssignmentRepository assignmentRepository;
	private final AssignmentSubmissionRepository submissionRepository;
	private final UserRepository userRepository;
	private final com.scorm.elevate.service.notificationService.NotificationService notificationService;
	private final MinioConfig minioConfig;
	private final com.scorm.elevate.service.presignedUrlCache.PresignedUrlCache presignedUrlCache;

	// ── Uploads ──────────────────────────────────────────────────

	/**
	 * Stores one coursework file.
	 *
	 * <p>Routed through the assignment-specific upload rather than the document
	 * one. That path capped files at 10MB and accepted only PDF, Word and Excel,
	 * so a PowerPoint failed twice over -- too large, and the wrong type -- which
	 * is what learners were hitting.
	 */
	public AssignmentUploadResponseDto uploadFile(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("File cannot be empty");
		}

		String contentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
		String key = minioConfig.uploadAssignmentFile(file, "assignments/files", "assignment");

		// Video gets the longer-lived link, since watching one outlasts a
		// document's viewing window.
		String url = contentType.startsWith("video/")
				? minioConfig.getVideoPresignedUrl(key)
				: minioConfig.getDocumentPresignedUrl(key);

		return new AssignmentUploadResponseDto(
				file.getOriginalFilename(), key, url, file.getContentType(), file.getSize()
		);
	}

	// ── Admin ────────────────────────────────────────────────────

	@Transactional
	public AssignmentResponseDto createAssignment(CreateAssignmentRequestDto dto) {
		User creator = getCurrentUser();

		Assignment assignment = Assignment.builder()
				.title(dto.title().trim())
				.instructions(dto.instructions())
				.dueDate(dto.dueDate())
				.createdById(creator.getId())
				.courseId(dto.courseId())
				.orderIndex(dto.orderIndex() == null ? 0 : dto.orderIndex())
				.attachmentsJson(serializeAttachments(dto.attachments()))
				.build();
		Assignment saved = assignmentRepository.save(assignment);

		List<UUID> learnerIds = resolveRecipients(dto);
		for (UUID learnerId : learnerIds) {
			if (!userRepository.existsById(learnerId)) {
				log.warn("Skipping assignment for unknown learner {}", learnerId);
				continue;
			}
			submissionRepository.save(AssignmentSubmission.builder()
					.assignmentId(saved.getId())
					.learnerId(learnerId)
					.status(AssignmentSubmissionStatus.ASSIGNED)
					.build());

			// Being marked told the learner; being given the work did not. Homework
			// appeared in the list and stayed there until somebody looked, which is
			// the half of the exchange that decides whether it is done on time.
			notificationService.notify(
					learnerId,
					com.scorm.elevate.enums.NotificationType.ASSIGNMENT_ASSIGNED,
					"New assignment: " + saved.getTitle(),
					saved.getDueDate() == null
							? "No due date has been set."
							: "It is due " + saved.getDueDate() + ".",
					"/learner?section=assignments"
			);
		}

		return toAdminDto(saved, false);
	}

	/** How many learners a course assignment would reach, for the authoring UI. */
	public int countCourseCohort(UUID courseId) {
		return (int) courseAssignmentRepository.findByCourseIdAndAccessRevokedFalse(courseId)
				.stream()
				.map(courseAssignment -> courseAssignment.getLearnerId())
				.filter(Objects::nonNull)
				.distinct()
				.count();
	}

	/**
	 * Who the assignment goes to.
	 *
	 * <p>When it belongs to a course, the course already knows its cohort, so the
	 * author is not asked to reselect those learners by hand. Explicit recipients
	 * still win, which allows assigning to a subset of a course.
	 *
	 * <p>Learners whose access to the course has been revoked are excluded.
	 */
	private List<UUID> resolveRecipients(CreateAssignmentRequestDto dto) {
		List<UUID> explicit = dto.learnerIds() == null
				? List.of()
				: dto.learnerIds().stream().filter(Objects::nonNull).distinct().toList();

		if (!explicit.isEmpty()) {
			return explicit;
		}

		if (dto.courseId() == null) {
			throw new BadRequestException(
					"Select at least one learner, or choose a course to assign to everyone enrolled on it."
			);
		}

		List<UUID> cohort = courseAssignmentRepository
				.findByCourseIdAndAccessRevokedFalse(dto.courseId())
				.stream()
				.map(courseAssignment -> courseAssignment.getLearnerId())
				.filter(Objects::nonNull)
				.distinct()
				.toList();

		if (cohort.isEmpty()) {
			throw new BadRequestException(
					"No learners are enrolled on that course yet, so there is nobody to assign this to."
			);
		}

		log.info("Assigning to {} learner(s) enrolled on course {}", cohort.size(), dto.courseId());
		return cohort;
	}

	public List<AssignmentResponseDto> listAssignments() {
		return assignmentRepository.findAllByOrderByCreatedAtDesc()
				.stream()
				.map(assignment -> toAdminDto(assignment, false))
				.collect(Collectors.toList());
	}

	/**
	 * The assignments that belong to a course, in the order the author arranged
	 * them. Assignment management and reporting continue to work off the full
	 * list; this is the course-sequence view of the same records.
	 */
	public List<AssignmentResponseDto> listAssignmentsForCourse(UUID courseId) {
		return assignmentRepository.findByCourseIdOrderByOrderIndexAscCreatedAtAsc(courseId)
				.stream()
				.map(assignment -> toAdminDto(assignment, false))
				.collect(Collectors.toList());
	}

	/** Persists a new ordering for a course's assignments. */
	@Transactional
	public List<AssignmentResponseDto> reorderCourseAssignments(UUID courseId, List<UUID> orderedIds) {
		if (orderedIds == null || orderedIds.isEmpty()) {
			throw new BadRequestException("Provide the assignment ids in their new order.");
		}

		List<Assignment> assignments = assignmentRepository.findByCourseIdOrderByOrderIndexAscCreatedAtAsc(courseId);
		Map<UUID, Assignment> byId = assignments.stream()
				.collect(Collectors.toMap(Assignment::getId, assignment -> assignment));

		int position = 0;
		for (UUID assignmentId : orderedIds) {
			Assignment assignment = byId.get(assignmentId);
			if (assignment == null) {
				throw new BadRequestException("Assignment " + assignmentId + " is not part of this course.");
			}
			assignment.setOrderIndex(position++);
			assignmentRepository.save(assignment);
		}

		return listAssignmentsForCourse(courseId);
	}

	public AssignmentResponseDto getAssignment(UUID id) {
		Assignment assignment = assignmentRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("Assignment not found"));
		return toAdminDto(assignment, true);
	}

	@Transactional
	public void deleteAssignment(UUID id) {
		Assignment assignment = assignmentRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("Assignment not found"));
		submissionRepository.deleteAll(submissionRepository.findByAssignmentIdOrderByCreatedAtAsc(id));
		assignmentRepository.delete(assignment);
	}

	// ── Learner ──────────────────────────────────────────────────

	public List<LearnerAssignmentResponseDto> listMyAssignments() {
		User learner = getCurrentUser();
		Map<UUID, Assignment> cache = new HashMap<>();
		return submissionRepository.findByLearnerIdOrderByCreatedAtDesc(learner.getId())
				.stream()
				.map(submission -> {
					Assignment assignment = cache.computeIfAbsent(submission.getAssignmentId(),
							aid -> assignmentRepository.findById(aid).orElse(null));
					return assignment == null ? null : toLearnerDto(assignment, submission);
				})
				.filter(Objects::nonNull)
				.collect(Collectors.toList());
	}

	@Transactional
	public LearnerAssignmentResponseDto submit(UUID submissionId, SubmitAssignmentRequestDto dto) {
		User learner = getCurrentUser();
		AssignmentSubmission submission = submissionRepository.findByIdAndLearnerId(submissionId, learner.getId())
				.orElseThrow(() -> new NotFoundException("Assignment submission not found"));

		// Marked work is finished business. Nothing stopped a second submit from
		// overwriting the answer and resetting the status, which discarded the
		// mark and the marker's feedback with no record that it had happened.
		if (submission.getStatus() == AssignmentSubmissionStatus.GRADED) {
			throw new BadRequestException("This assignment has already been marked and cannot be submitted again.");
		}

		boolean hasText = dto.answerText() != null && !dto.answerText().isBlank();
		boolean hasFiles = dto.attachments() != null && !dto.attachments().isEmpty();
		if (!hasText && !hasFiles) {
			throw new BadRequestException("Enter an answer or attach at least one file before submitting.");
		}

		submission.setAnswerText(dto.answerText());
		submission.setAttachmentsJson(serializeAttachments(dto.attachments()));
		submission.setStatus(AssignmentSubmissionStatus.SUBMITTED);
		submission.setSubmittedAt(Instant.now());
		AssignmentSubmission updated = submissionRepository.save(submission);

		Assignment assignment = assignmentRepository.findById(submission.getAssignmentId())
				.orElseThrow(() -> new NotFoundException("Assignment not found"));
		return toLearnerDto(assignment, updated);
	}

	/**
	 * Keeps what the learner has written so far without handing it in.
	 *
	 * <p>An answer lived in the browser until the moment it was submitted, so
	 * closing the tab, following a link or a crash lost it -- and an assignment
	 * answer is the longest thing a learner ever types here. There was no way to
	 * start one, go and read the material, and come back to it.
	 *
	 * <p>Deliberately permissive about content: a draft is allowed to be empty or
	 * half-finished, which is what makes it a draft. Only submitting requires
	 * something to have been said.
	 */
	@Transactional
	public LearnerAssignmentResponseDto saveDraft(UUID submissionId, SubmitAssignmentRequestDto dto) {
		User learner = getCurrentUser();
		AssignmentSubmission submission = submissionRepository.findByIdAndLearnerId(submissionId, learner.getId())
				.orElseThrow(() -> new NotFoundException("Assignment submission not found"));

		// Once handed in, the text on file is the submission itself; a stray
		// autosave must not be able to rewrite it.
		if (submission.getStatus() != AssignmentSubmissionStatus.ASSIGNED) {
			throw new BadRequestException("This assignment has already been handed in, so it can no longer be edited.");
		}

		submission.setAnswerText(dto.answerText());
		submission.setAttachmentsJson(serializeAttachments(dto.attachments()));
		AssignmentSubmission updated = submissionRepository.save(submission);

		Assignment assignment = assignmentRepository.findById(submission.getAssignmentId())
				.orElseThrow(() -> new NotFoundException("Assignment not found"));
		return toLearnerDto(assignment, updated);
	}

	/**
	 * Takes a submission back so it can be corrected.
	 *
	 * <p>Submitting was one click, immediate and final: the wrong file attached,
	 * or a half-finished answer sent by accident, could not be undone by the
	 * person who did it. The only remedy was to ask an administrator, who had no
	 * button for it either.
	 *
	 * <p>Refused once marked. Reopening work a teacher has already read and
	 * scored would invalidate the mark, which is not the learner's to do.
	 */
	@Transactional
	public LearnerAssignmentResponseDto withdraw(UUID submissionId) {
		User learner = getCurrentUser();
		AssignmentSubmission submission = submissionRepository.findByIdAndLearnerId(submissionId, learner.getId())
				.orElseThrow(() -> new NotFoundException("Assignment submission not found"));

		if (submission.getStatus() == AssignmentSubmissionStatus.GRADED) {
			throw new BadRequestException("This has already been marked, so it cannot be taken back.");
		}

		if (submission.getStatus() != AssignmentSubmissionStatus.SUBMITTED) {
			throw new BadRequestException("This has not been handed in.");
		}

		// The work itself is kept: taking it back is to correct it, not to
		// discard it, and retyping the answer is not part of the intent.
		submission.setStatus(AssignmentSubmissionStatus.ASSIGNED);
		submission.setSubmittedAt(null);
		AssignmentSubmission updated = submissionRepository.save(submission);

		Assignment assignment = assignmentRepository.findById(submission.getAssignmentId())
				.orElseThrow(() -> new NotFoundException("Assignment not found"));
		return toLearnerDto(assignment, updated);
	}

	// ── Mapping ──────────────────────────────────────────────────

	private AssignmentResponseDto toAdminDto(Assignment assignment, boolean includeSubmissions) {
		List<AssignmentSubmission> submissions = submissionRepository.findByAssignmentIdOrderByCreatedAtAsc(assignment.getId());
		int total = submissions.size();
		int submitted = (int) submissions.stream()
				.filter(s -> s.getStatus() == AssignmentSubmissionStatus.SUBMITTED)
				.count();

		List<AssignmentSubmissionResponseDto> submissionDtos = null;
		if (includeSubmissions) {
			submissionDtos = submissions.stream().map(this::toSubmissionDto).collect(Collectors.toList());
		}

		return new AssignmentResponseDto(
				assignment.getId(),
				assignment.getTitle(),
				assignment.getInstructions(),
				assignment.getDueDate(),
				assignment.getCourseId(),
				assignment.getOrderIndex(),
				resignAttachments(assignment.getAttachmentsJson()),
				total,
				submitted,
				assignment.getCreatedAt(),
				assignment.getUpdatedAt(),
				submissionDtos
		);
	}

	private AssignmentSubmissionResponseDto toSubmissionDto(AssignmentSubmission submission) {
		User learner = userRepository.findById(submission.getLearnerId()).orElse(null);
		String name = learner != null
				? (safe(learner.getFirstName()) + " " + safe(learner.getLastName())).trim()
				: "Unknown learner";
		return new AssignmentSubmissionResponseDto(
				submission.getId(),
				submission.getAssignmentId(),
				submission.getLearnerId(),
				name.isBlank() ? "Unknown learner" : name,
				learner != null ? learner.getEmail() : null,
				submission.getStatus(),
				submission.getAnswerText(),
				resignAttachments(submission.getAttachmentsJson()),
				submission.getFeedback(),
				submission.getSubmittedAt()
		);
	}

	/**
	 * Everything handed in for one assignment.
	 *
	 * <p>No endpoint returned this, so a teacher had no way to read what learners
	 * had submitted -- work went in and nobody could see it.
	 */
	@Transactional(readOnly = true)
	public List<SubmissionReviewDto> listSubmissions(UUID assignmentId) {
		assertCanMark();

		Assignment assignment = assignmentRepository.findById(assignmentId)
				                       .orElseThrow(() -> new NotFoundException("Assignment not found with id: " + assignmentId));

		return submissionRepository.findByAssignmentIdOrderByCreatedAtAsc(assignmentId).stream()
				       .map(submission -> toReviewDto(assignment, submission))
				       .toList();
	}

	/**
	 * Marks a submission.
	 *
	 * <p>The feedback column existed on the table and nothing ever wrote to it.
	 * Feedback without a score is allowed: a marker often wants to send work back
	 * with a comment before settling on a mark.
	 */
	@Transactional
	public SubmissionReviewDto grade(UUID submissionId, GradeSubmissionRequestDto request) {
		User marker = assertCanMark();

		AssignmentSubmission submission = submissionRepository.findById(submissionId)
				                                  .orElseThrow(() -> new NotFoundException("Submission not found with id: " + submissionId));

		if (submission.getStatus() == AssignmentSubmissionStatus.ASSIGNED) {
			throw new BadRequestException("Nothing has been handed in for this assignment yet.");
		}

		Assignment assignment = assignmentRepository.findById(submission.getAssignmentId())
				                       .orElseThrow(() -> new NotFoundException("Assignment not found for this submission"));

		if (request.score() != null) {
			submission.setScore(request.score());
			submission.setStatus(AssignmentSubmissionStatus.GRADED);
			submission.setGradedAt(Instant.now());
			submission.setGradedById(marker.getId());
		}
		if (request.feedback() != null) {
			submission.setFeedback(request.feedback());
		}

		AssignmentSubmission saved = submissionRepository.save(submission);

		// A mark the learner is never told about is a mark they find weeks later,
		// if at all.
		notificationService.notify(
				saved.getLearnerId(),
				com.scorm.elevate.enums.NotificationType.ASSIGNMENT_GRADED,
				saved.getScore() == null
						? "Feedback on " + assignment.getTitle()
						: assignment.getTitle() + " marked: " + saved.getScore() + "%",
				saved.getFeedback() == null || saved.getFeedback().isBlank()
						? "Open it to see your result."
						: saved.getFeedback(),
				assignment.getCourseId() == null ? "/learner" : "/course/" + assignment.getCourseId()
		);

		log.info("Submission {} marked by {}", submissionId, marker.getEmail());
		return toReviewDto(assignment, saved);
	}

	/** Only staff mark work. */
	private User assertCanMark() {
		String email = SecurityContextHolder.getContext().getAuthentication().getName();
		User user = userRepository.findByEmail(email)
				            .orElseThrow(() -> new NotFoundException("Authenticated user not found: " + email));

		if (user.getRole() != UserRole.ADMIN
				    && user.getRole() != UserRole.SUPER_ADMIN
				    && user.getRole() != UserRole.TEACHER) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException(
					"You are not allowed to mark submissions"
			);
		}
		return user;
	}

	private SubmissionReviewDto toReviewDto(Assignment assignment, AssignmentSubmission submission) {
		User learner = userRepository.findById(submission.getLearnerId()).orElse(null);

		boolean late = assignment.getDueDate() != null
				               && submission.getSubmittedAt() != null
				               && submission.getSubmittedAt()
						                  .isAfter(assignment.getDueDate().plusDays(1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant());

		return new SubmissionReviewDto(
				submission.getId(),
				assignment.getId(),
				assignment.getTitle(),
				assignment.getDueDate(),
				submission.getLearnerId(),
				learner == null ? "Unknown learner" : (learner.getFirstName() + " " + learner.getLastName()).trim(),
				learner == null ? null : learner.getEmail(),
				submission.getStatus(),
				submission.getAnswerText(),
				resignAttachments(submission.getAttachmentsJson()),
				submission.getScore(),
				submission.getFeedback(),
				submission.getSubmittedAt(),
				submission.getGradedAt(),
				late
		);
	}

	private LearnerAssignmentResponseDto toLearnerDto(Assignment assignment, AssignmentSubmission submission) {
		return new LearnerAssignmentResponseDto(
				submission.getId(),
				assignment.getId(),
				assignment.getTitle(),
				assignment.getInstructions(),
				assignment.getDueDate(),
				assignment.getCourseId(),
				assignment.getOrderIndex(),
				resignAttachments(assignment.getAttachmentsJson()),
				submission.getStatus(),
				submission.getAnswerText(),
				resignAttachments(submission.getAttachmentsJson()),
				submission.getFeedback(),
				submission.getSubmittedAt(),
				submission.getCreatedAt(),
				submission.getScore(),
				submission.getGradedAt()
		);
	}

	// ── Attachments (stored as keys, re-signed on read) ──────────

	private String serializeAttachments(List<AssignmentAttachmentDto> attachments) {
		if (attachments == null || attachments.isEmpty()) {
			return null;
		}
		try {
			List<AssignmentAttachmentDto> stored = attachments.stream()
					.filter(a -> a != null && a.key() != null && !a.key().isBlank())
					.map(a -> {
						// The upload already returns a bare object key; only strip a URL down to
						// a key when the client happened to send a full URL.
						String extracted = minioConfig.extractObjectKey(a.key());
						String key = (extracted != null && !extracted.isBlank()) ? extracted : a.key();
						return new AssignmentAttachmentDto(a.name(), key, null, a.mimeType(), a.sizeBytes());
					})
					.collect(Collectors.toList());
			return stored.isEmpty() ? null : MAPPER.writeValueAsString(stored);
		} catch (Exception e) {
			log.warn("Could not serialize assignment attachments: {}", e.getMessage());
			return null;
		}
	}

	private List<AssignmentAttachmentDto> resignAttachments(String json) {
		if (json == null || json.isBlank()) {
			return List.of();
		}
		try {
			List<AssignmentAttachmentDto> items = MAPPER.readValue(
					json, MAPPER.getTypeFactory().constructCollectionType(List.class, AssignmentAttachmentDto.class));
			return items.stream()
					.map(a -> new AssignmentAttachmentDto(a.name(), a.key(), presign(a.key(), a.mimeType()), a.mimeType(), a.sizeBytes()))
					.collect(Collectors.toList());
		} catch (Exception e) {
			log.warn("Could not read assignment attachments: {}", e.getMessage());
			return List.of();
		}
	}

	/**
	 * Cache windows, kept well inside each link's own validity so a cached URL is
	 * never handed out near its expiry: documents are signed for 30 minutes and
	 * video for 120.
	 */
	private static final java.time.Duration DOCUMENT_URL_TTL = java.time.Duration.ofMinutes(10);
	private static final java.time.Duration VIDEO_URL_TTL = java.time.Duration.ofMinutes(45);

	/**
	 * A viewable link for a stored attachment.
	 *
	 * <p>Cached because signing is pure work over the key and expiry: a list of
	 * ten submissions with three files each signed thirty URLs on every load, and
	 * every reload signed the same thirty again.
	 */
	private String presign(String key, String mimeType) {
		if (key == null || key.isBlank()) {
			return null;
		}

		String type = mimeType != null ? mimeType.toLowerCase(Locale.ROOT) : "";
		boolean isVideo = type.startsWith("video/") || key.toLowerCase(Locale.ROOT).contains("/videos/");

		return presignedUrlCache.get(
				key + "|" + (isVideo ? "video" : "document"),
				isVideo ? VIDEO_URL_TTL : DOCUMENT_URL_TTL,
				() -> {
					try {
						return isVideo
								? minioConfig.getVideoPresignedUrl(key)
								: minioConfig.getDocumentPresignedUrl(key);
					} catch (Exception e) {
						log.warn("Could not re-sign assignment attachment '{}': {}", key, e.getMessage());
						return null;
					}
				}
		);
	}

	private String safe(String value) {
		return value != null ? value : "";
	}

	private User getCurrentUser() {
		String email = SecurityContextHolder.getContext().getAuthentication().getName();
		return userRepository.findByEmail(email)
				.orElseThrow(() -> new NotFoundException("Authenticated user not found: " + email));
	}
}
