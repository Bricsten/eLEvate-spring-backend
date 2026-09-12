package com.scorm.elevate.service.scormAssignmentService;
import com.scorm.elevate.utils.displayNames.DisplayNames;

import com.scorm.elevate.dtos.assignment.UpdateAssignmentAccessRequestDto;
import com.scorm.elevate.dtos.scormAssignment.AssignScormRequestDto;
import com.scorm.elevate.dtos.scormAssignment.ScormAssignmentResponseDto;
import com.scorm.elevate.dtos.scormAssignment.UpdateScormAssignmentProgressRequestDto;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.entity.scormAssignment.ScormAssignment;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.entity.scormSession.ScormSession;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.repository.scormAssignmentRepository.ScormAssignmentRepository;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.certificateService.CertificateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class ScormAssignmentService {

	private final ScormAssignmentRepository scormAssignmentRepository;
	private final ScormContentRepository scormContentRepository;
	private final UserRepository userRepository;
	private final ProfileRepository profileRepository;
	private final CertificateService certificateService;
	private final com.scorm.elevate.service.notificationService.NotificationService notificationService;
	private final com.scorm.elevate.service.auditService.AuditService auditService;

	@Transactional
	public List<ScormAssignmentResponseDto> assignScorm(AssignScormRequestDto request) {
		User assigner = getCurrentUser();
		if (assigner.getRole() != UserRole.ADMIN
				&& assigner.getRole() != UserRole.SUPER_ADMIN
				&& assigner.getRole() != UserRole.TEACHER) {
			throw new BadRequestException("You are not allowed to assign SCORM packages");
		}

		ScormContent scormContent = findContentOrThrow(request.scormContentId());
		List<ScormAssignmentResponseDto> results = new ArrayList<>();

		for (UUID learnerId : request.learnerIds()) {
			User learner = userRepository.findById(learnerId)
					.orElseThrow(() -> new NotFoundException("Learner not found with id: " + learnerId));

			if (learner.getRole() != UserRole.STUDENT) {
				throw new BadRequestException("User " + learner.getEmail() + " is not a student");
			}

			ScormAssignment assignment = scormAssignmentRepository
					.findByScormContentIdAndLearnerId(scormContent.getId(), learner.getId())
					.orElseGet(() -> ScormAssignment.builder()
							.scormContentId(scormContent.getId())
							.learnerId(learner.getId())
							.progress(0)
							.status(CourseAssignmentStatus.ASSIGNED)
							.build());

			assignment.setAssignedById(assigner.getId());
			assignment.setDueDate(request.dueDate());
			assignment.setCanDownload(Boolean.TRUE.equals(request.canDownload()));
			assignment.setAccessRevoked(Boolean.FALSE);
			if (assignment.getStatus() == null) {
				assignment.setStatus(CourseAssignmentStatus.ASSIGNED);
			}

			ScormAssignment saved = scormAssignmentRepository.save(assignment);

			// The request carried a notifyLearners flag that nothing read, so being
			// given a package was silent: it appeared in the list if the learner
			// happened to look. Courses were fixed; packages were left behind.
			if (!Boolean.FALSE.equals(request.notifyLearners())) {
				notificationService.notify(
						learner.getId(),
						com.scorm.elevate.enums.NotificationType.PACKAGE_ASSIGNED,
						"New package: " + scormContent.getTitle(),
						request.dueDate() == null
								? "It has been added to your learning."
								: "It is due " + request.dueDate() + ".",
						"/player/" + scormContent.getId()
				);
			}

			results.add(toDto(saved, scormContent, learner, assigner));
		}

		log.info("Assigned SCORM package {} to {} learner(s) by {}", scormContent.getId(), request.learnerIds().size(), assigner.getEmail());
		return results;
	}

	@Transactional(readOnly = true)
	public List<ScormAssignmentResponseDto> listAssignmentsForCurrentUser() {
		User currentUser = getCurrentUser();
		if (currentUser.getRole() == UserRole.STUDENT) {
			return scormAssignmentRepository.findByLearnerIdOrderByCreatedAtDesc(currentUser.getId())
					.stream()
					.map(assignment -> toDto(assignment, assignment.getScormContentId(), currentUser.getId()))
					.filter(java.util.Objects::nonNull)
					.toList();
		}

		return scormAssignmentRepository.findAllByOrderByCreatedAtDesc()
				.stream()
				.map(assignment -> toDto(assignment, assignment.getScormContentId(), assignment.getLearnerId()))
				.filter(java.util.Objects::nonNull)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ScormAssignmentResponseDto> listDownloadableAssignmentsForCurrentUser() {
		User currentUser = getCurrentUser();
		if (currentUser.getRole() == UserRole.STUDENT) {
			return scormAssignmentRepository.findByLearnerIdAndCanDownloadTrueAndAccessRevokedFalseOrderByCreatedAtDesc(currentUser.getId())
					.stream()
					.map(assignment -> toDto(assignment, assignment.getScormContentId(), currentUser.getId()))
					.filter(java.util.Objects::nonNull)
					.toList();
		}

		return scormAssignmentRepository.findAllByOrderByCreatedAtDesc()
				.stream()
				.filter(assignment -> Boolean.TRUE.equals(assignment.getCanDownload()) && !Boolean.TRUE.equals(assignment.getAccessRevoked()))
				.map(assignment -> toDto(assignment, assignment.getScormContentId(), assignment.getLearnerId()))
				.filter(java.util.Objects::nonNull)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ScormAssignmentResponseDto> listAssignmentsForLearner(UUID learnerId) {
		User learner = userRepository.findById(learnerId)
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + learnerId));

		return scormAssignmentRepository.findByLearnerIdOrderByCreatedAtDesc(learnerId)
				.stream()
				.map(assignment -> toDto(assignment, assignment.getScormContentId(), learner.getId()))
				.filter(java.util.Objects::nonNull)
				.toList();
	}

	@Transactional(readOnly = true)
	public List<ScormAssignmentResponseDto> listAllAssignments() {
		return scormAssignmentRepository.findAllByOrderByCreatedAtDesc()
				.stream()
				.map(assignment -> toDto(assignment, assignment.getScormContentId(), assignment.getLearnerId()))
				.filter(java.util.Objects::nonNull)
				.toList();
	}

	@Transactional
	public ScormAssignmentResponseDto updateProgress(UUID assignmentId, UpdateScormAssignmentProgressRequestDto request) {
		User currentUser = getCurrentUser();
		ScormAssignment assignment = scormAssignmentRepository.findById(assignmentId)
				.orElseThrow(() -> new NotFoundException("SCORM assignment not found with id: " + assignmentId));

		boolean isOwner = assignment.getLearnerId().equals(currentUser.getId());
		boolean isPrivileged = currentUser.getRole() == UserRole.ADMIN
				|| currentUser.getRole() == UserRole.SUPER_ADMIN
				|| currentUser.getRole() == UserRole.TEACHER;
		if (!isOwner && !isPrivileged) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException("You are not allowed to update this assignment");
		}
		if (Boolean.TRUE.equals(assignment.getAccessRevoked())) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException("Access revoked. Please contact an administrator.");
		}

		Integer progress = request.progress() == null ? 0 : Math.max(0, Math.min(100, request.progress()));
		assignment.setProgress(progress);

		CourseAssignmentStatus status = request.status();
		if (status == null) {
			status = progress >= 100 ? CourseAssignmentStatus.COMPLETED : progress > 0 ? CourseAssignmentStatus.IN_PROGRESS : CourseAssignmentStatus.ASSIGNED;
		}
		assignment.setStatus(status);

		if (request.completedAt() != null) {
			assignment.setCompletedAt(request.completedAt());
		} else if (progress >= 100 && assignment.getCompletedAt() == null) {
			assignment.setCompletedAt(Instant.now());
		} else if (progress < 100 && status != CourseAssignmentStatus.COMPLETED) {
			assignment.setCompletedAt(null);
		}

		ScormContent scormContent = findContentOrThrow(assignment.getScormContentId());
		User learner = userRepository.findById(assignment.getLearnerId())
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + assignment.getLearnerId()));
		User assigner = assignment.getAssignedById() != null
				? userRepository.findById(assignment.getAssignedById()).orElse(null)
				: null;

		ScormAssignment saved = scormAssignmentRepository.save(assignment);
		issueCertificateIfCompleted(saved, scormContent, learner);
		return toDto(saved, scormContent, learner, assigner);
	}

	@Transactional
	public ScormAssignmentResponseDto syncFromSession(UUID scormContentId, UUID learnerId, ScormSession session, boolean isNewSession) {
		ScormContent scormContent = findContentOrThrow(scormContentId);
		User learner = userRepository.findById(learnerId)
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + learnerId));

		ScormAssignment assignment = scormAssignmentRepository
				.findByScormContentIdAndLearnerId(scormContentId, learnerId)
				.orElseGet(() -> ScormAssignment.builder()
						.scormContentId(scormContentId)
						.learnerId(learnerId)
						.progress(0)
						.status(CourseAssignmentStatus.ASSIGNED)
						.build());

		if (Boolean.TRUE.equals(assignment.getAccessRevoked())) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException("Access revoked. Please contact an administrator.");
		}

		assignment.setProgress(session.getProgress() != null ? session.getProgress() : 0);
		assignment.setStatus(resolveStatus(session));
		if (assignment.getCanDownload() == null) {
			assignment.setCanDownload(Boolean.FALSE);
		}
		if (assignment.getAccessRevoked() == null) {
			assignment.setAccessRevoked(Boolean.FALSE);
		}
		if (session.getCompletedAt() != null) {
			assignment.setCompletedAt(session.getCompletedAt());
		} else if (assignment.getStatus() != CourseAssignmentStatus.COMPLETED) {
			assignment.setCompletedAt(null);
		}

		ScormAssignment saved = scormAssignmentRepository.save(assignment);
		User assigner = saved.getAssignedById() != null
				? userRepository.findById(saved.getAssignedById()).orElse(null)
				: null;
		return toDto(saved, scormContent, learner, assigner);
	}

	@Transactional
	public ScormAssignmentResponseDto updateAccess(UUID assignmentId, UpdateAssignmentAccessRequestDto request) {
		User currentUser = getCurrentUser();
		if (currentUser.getRole() != UserRole.ADMIN
				&& currentUser.getRole() != UserRole.SUPER_ADMIN
				&& currentUser.getRole() != UserRole.TEACHER) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException("You are not allowed to update assignment access");
		}

		ScormAssignment assignment = scormAssignmentRepository.findById(assignmentId)
				.orElseThrow(() -> new NotFoundException("SCORM assignment not found with id: " + assignmentId));

		boolean wasRevoked = Boolean.TRUE.equals(assignment.getAccessRevoked());
		boolean nowRevoked = Boolean.TRUE.equals(request.accessRevoked());
		assignment.setAccessRevoked(nowRevoked);

		if (request.canDownload() != null) {
			assignment.setCanDownload(request.canDownload());
		}

		ScormContent scormContent = findContentOrThrow(assignment.getScormContentId());
		User learner = userRepository.findById(assignment.getLearnerId())
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + assignment.getLearnerId()));
		User assigner = assignment.getAssignedById() != null
				? userRepository.findById(assignment.getAssignedById()).orElse(null)
				: null;

		ScormAssignment saved = scormAssignmentRepository.save(assignment);

		// Only on the change: re-saving an already-revoked assignment should not
		// tell the learner a second time.
		if (nowRevoked != wasRevoked) {
			// The course equivalent is recorded; this one was not, so who withdrew
			// a learner's package depended on which kind of thing it was.
			auditService.record(
					nowRevoked
							? com.scorm.elevate.service.auditService.AuditService.PACKAGE_ACCESS_REVOKED
							: com.scorm.elevate.service.auditService.AuditService.PACKAGE_ACCESS_RESTORED,
					"SCORM_ASSIGNMENT",
					saved.getId(),
					learner.getEmail() + " on " + scormContent.getTitle(),
					null
			);

			notificationService.notify(
					learner.getId(),
					nowRevoked
							? com.scorm.elevate.enums.NotificationType.ACCESS_REVOKED
							: com.scorm.elevate.enums.NotificationType.PACKAGE_ASSIGNED,
					nowRevoked
							? "Access withdrawn: " + scormContent.getTitle()
							: "Access restored: " + scormContent.getTitle(),
					nowRevoked
							? "An administrator has withdrawn your access to this package. Your progress is kept. Ask them if you think this is a mistake."
							: "You can carry on where you left off.",
					nowRevoked ? null : "/player/" + scormContent.getId()
			);
		}

		return toDto(saved, scormContent, learner, assigner);
	}

	private ScormContent findContentOrThrow(UUID id) {
		return scormContentRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("SCORM package not found with id: " + id));
	}

	/**
	 * Null-tolerant mapper used by listings: an assignment whose SCORM package or learner has
	 * since been deleted is skipped (returns null) rather than failing the whole list with a 404.
	 */
	private ScormAssignmentResponseDto toDto(ScormAssignment assignment, UUID scormContentId, UUID learnerId) {
		ScormContent scormContent = scormContentRepository.findById(scormContentId).orElse(null);
		User learner = userRepository.findById(learnerId).orElse(null);
		if (scormContent == null || learner == null) {
			return null;
		}
		User assigner = assignment.getAssignedById() != null
				? userRepository.findById(assignment.getAssignedById()).orElse(null)
				: null;
		return toDto(assignment, scormContent, learner, assigner);
	}

	private ScormAssignmentResponseDto toDto(ScormAssignment assignment, ScormContent scormContent, User learner, User assigner) {
		String learnerName = ((learner.getFirstName() == null ? "" : learner.getFirstName()) + " "
				+ (learner.getLastName() == null ? "" : learner.getLastName())).trim();
		String learnerEmail = learner.getEmail();
		String assignedByName = assigner != null
				? ((assigner.getFirstName() == null ? "" : assigner.getFirstName()) + " "
				+ (assigner.getLastName() == null ? "" : assigner.getLastName())).trim()
				: "Self enrolled";

		return new ScormAssignmentResponseDto(
				assignment.getId(),
				scormContent.getId(),
				scormContent.getTitle(),
				scormContent.getDescription(),
				scormContent.getPackageVersion(),
				scormContent.getScormVersion(),
				scormContent.getCategory(),
				scormContent.getThumbnail(),
				scormContent.getEstimatedDuration(),
				learner.getId(),
				learnerName,
				learnerEmail,
				assignment.getAssignedById(),
				assignedByName,
				assignment.getDueDate(),
				Boolean.TRUE.equals(assignment.getCanDownload()),
				Boolean.TRUE.equals(assignment.getAccessRevoked()),
				assignment.getStatus(),
				assignment.getProgress(),
				assignment.getCompletedAt(),
				assignment.getCreatedAt(),
				assignment.getUpdatedAt()
		);
	}

	/**
	 * Authorizes the current user to download a SCORM package. Staff (admin/super-admin/teacher)
	 * may download anything; a learner may only download a package that has been assigned to them
	 * with download access granted and not revoked.
	 */
	@Transactional(readOnly = true)
	public void assertCurrentUserCanDownload(UUID scormContentId) {
		User user = getCurrentUser();
		if (user.getRole() == UserRole.ADMIN
				|| user.getRole() == UserRole.SUPER_ADMIN
				|| user.getRole() == UserRole.TEACHER) {
			return;
		}

		ScormAssignment assignment = scormAssignmentRepository
				.findByScormContentIdAndLearnerId(scormContentId, user.getId())
				.orElseThrow(() -> new com.scorm.elevate.exception.forbiddenException.ForbiddenException(
						"This package has not been assigned to you for download"));

		if (!Boolean.TRUE.equals(assignment.getCanDownload())
				|| Boolean.TRUE.equals(assignment.getAccessRevoked())) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException(
					"Download access for this package has not been granted");
		}
	}

	/**
	 * Authorises the current user to open a package, and says who they are.
	 *
	 * <p>Launching had no check at all: any signed-in learner could open any
	 * package by pasting its id, private ones included. A public package is open
	 * to anyone signed in -- that is what public means, and it is how self-service
	 * enrolment works -- while a private one requires an assignment that has not
	 * been revoked.
	 *
	 * @return the learner the session belongs to
	 */
	@Transactional(readOnly = true)
	public User assertCurrentUserCanLaunch(UUID scormContentId) {
		User user = getCurrentUser();

		if (user.getRole() == UserRole.ADMIN
				|| user.getRole() == UserRole.SUPER_ADMIN
				|| user.getRole() == UserRole.TEACHER) {
			return user;
		}

		ScormContent content = scormContentRepository.findById(scormContentId)
				.orElseThrow(() -> new NotFoundException("SCORM content not found with id: " + scormContentId));

		if (content.getVisibility() == ContentVisibilityType.PUBLIC) {
			return user;
		}

		ScormAssignment assignment = scormAssignmentRepository
				.findByScormContentIdAndLearnerId(scormContentId, user.getId())
				.orElseThrow(() -> new com.scorm.elevate.exception.forbiddenException.ForbiddenException(
						"This package has not been shared with you"));

		if (Boolean.TRUE.equals(assignment.getAccessRevoked())) {
			throw new com.scorm.elevate.exception.forbiddenException.ForbiddenException(
					"Your access to this package has been withdrawn");
		}

		return user;
	}

	private User getCurrentUser() {
		String email = SecurityContextHolder.getContext().getAuthentication().getName();
		return userRepository.findByEmail(email)
				.orElseThrow(() -> new NotFoundException("Authenticated user not found: " + email));
	}

	private CourseAssignmentStatus resolveStatus(ScormSession session) {
		if (session.getStatus() != null && session.getStatus().name().equalsIgnoreCase("COMPLETED")) {
			return CourseAssignmentStatus.COMPLETED;
		}
		Integer progress = session.getProgress() == null ? 0 : session.getProgress();
		return progress > 0 ? CourseAssignmentStatus.IN_PROGRESS : CourseAssignmentStatus.ASSIGNED;
	}

	private void issueCertificateIfCompleted(ScormAssignment assignment, ScormContent content, User learner) {
		if (assignment.getStatus() != CourseAssignmentStatus.COMPLETED) {
			return;
		}

		String recipientName = profileRepository.findByEmail(learner.getEmail())
				.map(Profile::getFullName)
				.map(String::trim)
				.filter(name -> !name.isBlank())
				.orElseGet(() -> DisplayNames.joinOrEmailLocalPart(
						learner.getEmail(), learner.getFirstName(), learner.getLastName()
				));

		if (recipientName.isBlank()) {
			log.warn("Skipping certificate issuance for learner {} because recipient name is blank", learner.getEmail());
			return;
		}

		LocalDate issueDate = assignment.getCompletedAt() != null
				? assignment.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate()
				: LocalDate.now();
		Long completionDurationMinutes = content.getEstimatedDuration();

		certificateService.issueCertificateForCompletion(
				recipientName,
				content.getTitle(),
				issueDate,
				completionDurationMinutes,
				learner.getId(),
				"SCORM_ASSIGNMENT",
				assignment.getId()
		);
		log.info("Certificate issued or already existed for learner '{}' and SCORM '{}'", recipientName, content.getTitle());
	}
}
