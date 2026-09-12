package com.scorm.elevate.service.courseAssignmentService;
import com.scorm.elevate.utils.displayNames.DisplayNames;

import com.scorm.elevate.dtos.courseAssignment.AssignCourseRequestDto;
import com.scorm.elevate.dtos.assignment.UpdateAssignmentAccessRequestDto;
import com.scorm.elevate.dtos.courseAssignment.CourseAssignmentResponseDto;
import com.scorm.elevate.dtos.courseAssignment.UpdateCourseAssignmentProgressRequestDto;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.forbiddenException.ForbiddenException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.certificateService.CertificateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.time.Instant;
import java.time.ZoneId;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class CourseAssignmentService {

	private final CourseAssignmentRepository courseAssignmentRepository;
	private final CourseRepository courseRepository;
	private final UserRepository userRepository;
	private final com.scorm.elevate.service.notificationService.NotificationService notificationService;
	private final com.scorm.elevate.service.auditService.AuditService auditService;
	private final ProfileRepository profileRepository;
	private final CertificateService certificateService;

	/**
	 * Enrols the signed-in learner on a public course.
	 *
	 * <p>The Explore tab already offered an "Enroll" button, but it only navigated
	 * to the course; no enrolment was created. A learner could then study a course
	 * they were not enrolled on, and because progress is recorded against the
	 * enrolment, everything they did was discarded on reload and no certificate
	 * could ever be earned.
	 */
	@Transactional
	public CourseAssignmentResponseDto selfEnrol(UUID courseId) {
		User learner = getCurrentUser();

		if (learner.getRole() != UserRole.STUDENT) {
			throw new BadRequestException(
					"Only learners can enrol themselves. Staff already have access to every course."
			);
		}

		Course course = courseRepository.findById(courseId)
				.orElseThrow(() -> new NotFoundException("Course not found with id: " + courseId));

		// Self-enrolment is a property of the course being public. A private course
		// is joined only by someone enrolling you.
		if (course.getVisibility() != ContentVisibilityType.PUBLIC) {
			throw new ForbiddenException(
					"This course is not open for self-enrolment. Ask an administrator to enrol you."
			);
		}

		CourseAssignment existing = courseAssignmentRepository
				.findByCourseIdAndLearnerId(course.getId(), learner.getId())
				.orElse(null);

		if (existing != null) {
			// Access was taken away deliberately; re-joining must not undo that.
			if (Boolean.TRUE.equals(existing.getAccessRevoked())) {
				throw new ForbiddenException(
						"Your access to this course was removed. Please contact an administrator."
				);
			}
			// Already enrolled: return the enrolment rather than erroring, so a second
			// click simply takes the learner to the course.
			return toDto(existing, course, learner, learner);
		}

		CourseAssignment enrolment = courseAssignmentRepository.save(
				CourseAssignment.builder()
						.courseId(course.getId())
						.learnerId(learner.getId())
						// Self-enrolled, so the learner is their own assigner.
						.assignedById(learner.getId())
						.progress(0)
						.status(CourseAssignmentStatus.ASSIGNED)
						.accessRevoked(Boolean.FALSE)
						.build()
		);

		log.info("Learner {} self-enrolled on public course {}", learner.getEmail(), course.getId());
		return toDto(enrolment, course, learner, learner);
	}

	@Transactional
	public List<CourseAssignmentResponseDto> assignCourse(AssignCourseRequestDto request) {
		User assigner = getCurrentUser();
		if (assigner.getRole() != UserRole.ADMIN
				&& assigner.getRole() != UserRole.SUPER_ADMIN
				&& assigner.getRole() != UserRole.TEACHER) {
			throw new BadRequestException("You are not allowed to assign courses");
		}

		Course course = courseRepository.findById(request.courseId())
				.orElseThrow(() -> new NotFoundException("Course not found with id: " + request.courseId()));

		List<CourseAssignmentResponseDto> results = new ArrayList<>();
		for (UUID learnerId : request.learnerIds()) {
			User learner = userRepository.findById(learnerId)
					.orElseThrow(() -> new NotFoundException("Learner not found with id: " + learnerId));

			if (learner.getRole() != UserRole.STUDENT) {
				throw new BadRequestException("User " + learner.getEmail() + " is not a student");
			}

			CourseAssignment assignment = courseAssignmentRepository
					.findByCourseIdAndLearnerId(course.getId(), learner.getId())
					.orElseGet(() -> CourseAssignment.builder()
							.courseId(course.getId())
							.learnerId(learner.getId())
							.progress(0)
							.status(CourseAssignmentStatus.ASSIGNED)
							.build());

			assignment.setAssignedById(assigner.getId());
			assignment.setDueDate(request.dueDate());
			assignment.setAccessRevoked(Boolean.FALSE);
			// Off unless the assigner asked for it: downloading hands over the whole
			// course, so it is not something enrolment should imply.
			assignment.setCanDownload(Boolean.TRUE.equals(request.canDownload()));

			// notifyLearners was accepted by the API and read by nothing: the browser
			// sent it as true and no learner was ever told.
			if (!Boolean.FALSE.equals(request.notifyLearners())) {
				notificationService.notify(
						learner.getId(),
						com.scorm.elevate.enums.NotificationType.COURSE_ASSIGNED,
						"New course: " + course.getTitle(),
						request.dueDate() == null
								? "It has been added to your courses."
								: "It is due " + request.dueDate() + ".",
						"/course/" + course.getId()
				);
			}
			if (assignment.getStatus() == null) {
				assignment.setStatus(CourseAssignmentStatus.ASSIGNED);
			}

			CourseAssignment saved = courseAssignmentRepository.save(assignment);
			results.add(toDto(saved, course, learner, assigner));
		}

		log.info("Assigned course {} to {} learner(s) by {}", course.getId(), request.learnerIds().size(), assigner.getEmail());
		return results;
	}

	@Transactional(readOnly = true)
	public List<CourseAssignmentResponseDto> listAssignmentsForCurrentUser() {
		User currentUser = getCurrentUser();
		if (currentUser.getRole() == UserRole.STUDENT) {
			return courseAssignmentRepository.findByLearnerIdOrderByCreatedAtDesc(currentUser.getId())
					.stream()
					.map(assignment -> toDto(assignment, assignment.getCourseId(), currentUser.getId()))
					.toList();
		}

		return courseAssignmentRepository.findAllByOrderByCreatedAtDesc()
				.stream()
				.map(assignment -> toDto(assignment, assignment.getCourseId(), assignment.getLearnerId()))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<CourseAssignmentResponseDto> listAssignmentsForLearner(UUID learnerId) {
		User learner = userRepository.findById(learnerId)
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + learnerId));
		return courseAssignmentRepository.findByLearnerIdOrderByCreatedAtDesc(learnerId)
				.stream()
				.map(assignment -> toDto(assignment, assignment.getCourseId(), learner.getId()))
				.toList();
	}

	@Transactional(readOnly = true)
	public List<CourseAssignmentResponseDto> listAllAssignments() {
		return courseAssignmentRepository.findAllByOrderByCreatedAtDesc()
				.stream()
				.map(assignment -> toDto(assignment, assignment.getCourseId(), assignment.getLearnerId()))
				.toList();
	}

	@Transactional
	public CourseAssignmentResponseDto updateProgress(UUID assignmentId, UpdateCourseAssignmentProgressRequestDto request) {
		User currentUser = getCurrentUser();
		CourseAssignment assignment = courseAssignmentRepository.findById(assignmentId)
				.orElseThrow(() -> new NotFoundException("Course assignment not found with id: " + assignmentId));

		boolean isOwner = assignment.getLearnerId().equals(currentUser.getId());
		boolean isPrivileged = currentUser.getRole() == UserRole.ADMIN
				|| currentUser.getRole() == UserRole.SUPER_ADMIN
				|| currentUser.getRole() == UserRole.TEACHER;
		if (!isOwner && !isPrivileged) {
			throw new ForbiddenException("You are not allowed to update this assignment");
		}
		if (Boolean.TRUE.equals(assignment.getAccessRevoked())) {
			throw new ForbiddenException("Access revoked. Please contact an administrator.");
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

		Course course = courseRepository.findById(assignment.getCourseId())
				.orElseThrow(() -> new NotFoundException("Course not found with id: " + assignment.getCourseId()));
		User learner = userRepository.findById(assignment.getLearnerId())
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + assignment.getLearnerId()));
		User assigner = userRepository.findById(assignment.getAssignedById())
				.orElseThrow(() -> new NotFoundException("Assigner not found with id: " + assignment.getAssignedById()));

		CourseAssignment saved = courseAssignmentRepository.save(assignment);
		issueCertificateIfCompleted(saved, course, learner);
		return toDto(saved, course, learner, assigner);
	}

	@Transactional
	public CourseAssignmentResponseDto updateAccess(UUID assignmentId, UpdateAssignmentAccessRequestDto request) {
		User currentUser = getCurrentUser();
		if (currentUser.getRole() != UserRole.ADMIN
				&& currentUser.getRole() != UserRole.SUPER_ADMIN
				&& currentUser.getRole() != UserRole.TEACHER) {
			throw new ForbiddenException("You are not allowed to update assignment access");
		}

		CourseAssignment assignment = courseAssignmentRepository.findById(assignmentId)
				.orElseThrow(() -> new NotFoundException("Course assignment not found with id: " + assignmentId));

		boolean wasRevoked = Boolean.TRUE.equals(assignment.getAccessRevoked());
		boolean nowRevoked = Boolean.TRUE.equals(request.accessRevoked());
		assignment.setAccessRevoked(nowRevoked);

		// Null means "leave it alone": revoking access should not quietly withdraw
		// a download permission that was granted separately.
		if (request.canDownload() != null) {
			assignment.setCanDownload(request.canDownload());
		}

		Course course = courseRepository.findById(assignment.getCourseId())
				.orElseThrow(() -> new NotFoundException("Course not found with id: " + assignment.getCourseId()));
		User learner = userRepository.findById(assignment.getLearnerId())
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + assignment.getLearnerId()));
		User assigner = userRepository.findById(assignment.getAssignedById())
				.orElseThrow(() -> new NotFoundException("Assigner not found with id: " + assignment.getAssignedById()));

		CourseAssignment saved = courseAssignmentRepository.save(assignment);

		// Only on the change, so re-saving an already-revoked assignment does not
		// tell the learner again. Losing a course you were part-way through used to
		// be discovered as an error message in the player, with nothing to say who
		// had done it or that it was deliberate.
		if (nowRevoked != wasRevoked) {
			// Who withdrew this, and when. The question a learner asks first had no
			// answer anywhere in the platform.
			auditService.record(
					nowRevoked
							? com.scorm.elevate.service.auditService.AuditService.COURSE_ACCESS_REVOKED
							: com.scorm.elevate.service.auditService.AuditService.COURSE_ACCESS_RESTORED,
					"COURSE_ASSIGNMENT",
					saved.getId(),
					learner.getEmail() + " on " + course.getTitle(),
					null
			);

			notificationService.notify(
					learner.getId(),
					nowRevoked
							? com.scorm.elevate.enums.NotificationType.ACCESS_REVOKED
							: com.scorm.elevate.enums.NotificationType.COURSE_ASSIGNED,
					nowRevoked
							? "Access withdrawn: " + course.getTitle()
							: "Access restored: " + course.getTitle(),
					nowRevoked
							? "An administrator has withdrawn your access to this course. Your progress is kept. Ask them if you think this is a mistake."
							: "You can carry on where you left off.",
					nowRevoked ? null : "/course/" + course.getId()
			);
		}

		return toDto(saved, course, learner, assigner);
	}

	private CourseAssignmentResponseDto toDto(CourseAssignment assignment, UUID courseId, UUID learnerId) {
		Course course = courseRepository.findById(courseId)
				.orElseThrow(() -> new NotFoundException("Course not found with id: " + courseId));
		User learner = userRepository.findById(learnerId)
				.orElseThrow(() -> new NotFoundException("Learner not found with id: " + learnerId));
		User assigner = userRepository.findById(assignment.getAssignedById())
				.orElseThrow(() -> new NotFoundException("Assigner not found with id: " + assignment.getAssignedById()));
		return toDto(assignment, course, learner, assigner);
	}

	private CourseAssignmentResponseDto toDto(CourseAssignment assignment, Course course, User learner, User assigner) {
		return new CourseAssignmentResponseDto(
				assignment.getId(),
				course.getId(),
				course.getTitle(),
				course.getDescription(),
				course.getCategory(),
				course.getLanguage(),
				course.getEstimatedDuration(),
				course.getThumbnail(),
				course.getPrice(),
				learner.getId(),
				learner.getFirstName() + " " + learner.getLastName(),
				learner.getEmail(),
				assigner.getId(),
				assigner.getFirstName() + " " + assigner.getLastName(),
				assignment.getDueDate(),
				Boolean.TRUE.equals(assignment.getAccessRevoked()),
				Boolean.TRUE.equals(assignment.getCanDownload()),
				assignment.getStatus(),
				assignment.getProgress(),
				assignment.getCompletedAt(),
				assignment.getCreatedAt(),
				assignment.getUpdatedAt()
		);
	}

	private User getCurrentUser() {
		String email = SecurityContextHolder.getContext().getAuthentication().getName();
		return userRepository.findByEmail(email)
				.orElseThrow(() -> new NotFoundException("Authenticated user not found: " + email));
	}

	private void issueCertificateIfCompleted(CourseAssignment assignment, Course course, User learner) {
		if (assignment.getStatus() != CourseAssignmentStatus.COMPLETED) {
			return;
		}

		String recipientName = profileRepository.findByEmail(learner.getEmail())
				.map(Profile::getFullName)
				.map(String::trim)
				.filter(name -> !name.isBlank())
				.orElseGet(() -> DisplayNames.join(learner.getFirstName(), learner.getLastName()));

		// A learner with no profile name previously got no certificate at all, with
		// nothing surfaced to explain why. Fall back to the email local part so the
		// certificate is still issued and can be corrected later.
		if (recipientName.isBlank()) {
			recipientName = learner.getEmail() == null ? "" : learner.getEmail().split("@")[0].trim();
			log.warn(
					"Learner {} has no profile name; issuing certificate as '{}'",
					learner.getEmail(), recipientName
			);
		}

		if (recipientName.isBlank()) {
			log.error("Cannot issue certificate for {}: no usable recipient name", learner.getEmail());
			return;
		}

		LocalDate issueDate = assignment.getCompletedAt() != null
				? assignment.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate()
				: LocalDate.now();
		Long completionDurationMinutes = course.getTimeRequirement() != null && course.getTimeRequirement() > 0
				? course.getTimeRequirement()
				: course.getEstimatedDuration();

		// Idempotent: the certificate service returns the existing certificate if one already exists.
		certificateService.issueCertificateForCompletion(
				recipientName,
				course.getTitle(),
				issueDate,
				completionDurationMinutes,
				learner.getId(),
				"COURSE_ASSIGNMENT",
				assignment.getId()
		);
		log.info("Certificate issued or already existed for learner '{}' and course '{}'", recipientName, course.getTitle());
	}
}
