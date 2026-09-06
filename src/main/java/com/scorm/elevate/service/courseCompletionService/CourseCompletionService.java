package com.scorm.elevate.service.courseCompletionService;
import com.scorm.elevate.dtos.courseCompletion.CompletionRequirementDto;
import com.scorm.elevate.dtos.courseCompletion.CourseCompletionStatusDto;
import com.scorm.elevate.entity.assignment.Assignment;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.AssignmentSubmissionStatus;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.assignmentRepository.AssignmentRepository;
import com.scorm.elevate.repository.assignmentRepository.AssignmentSubmissionRepository;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.quizAttemptRepository.QuizAttemptRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Explains what a learner still has to do before a course completes.
 *
 * <p>A learner who satisfied the apparent completion requirements and received
 * no certificate had nothing to look at. Rather than a single yes/no, this
 * returns each requirement, whether it is met, and what remains if it is not.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseCompletionService {

	private final CourseRepository courseRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final QuizAttemptRepository quizAttemptRepository;
	private final AssignmentRepository assignmentRepository;
	private final AssignmentSubmissionRepository assignmentSubmissionRepository;
	private final UserRepository userRepository;
	private final com.scorm.elevate.repository.certificateRepository.CertificateRepository certificateRepository;

	@Transactional(readOnly = true)
	public CourseCompletionStatusDto getStatus(UUID courseId) {
		User learner = currentUser();
		Course course = courseRepository.findById(courseId)
				.orElseThrow(() -> new NotFoundException("Course not found: " + courseId));

		CourseAssignment enrolment = courseAssignmentRepository
				.findByCourseIdAndLearnerId(courseId, learner.getId())
				.orElse(null);

		List<CompletionRequirementDto> requirements = new ArrayList<>();
		requirements.add(enrolmentRequirement(enrolment));
		requirements.add(progressRequirement(enrolment));
		requirements.addAll(quizRequirements(course, learner.getId()));
		assignmentRequirement(courseId, learner.getId()).ifPresent(requirements::add);

		long met = requirements.stream().filter(CompletionRequirementDto::met).count();

		return new CourseCompletionStatusDto(
				met == requirements.size(),
				// Whether a certificate actually exists, not whether the enrolment is
				// marked complete. The two came apart whenever issuing failed, and the
				// learner was told their certificate was issued when none had been.
				certificateExistsFor(enrolment),
				(int) met,
				requirements.size(),
				requirements
		);
	}

	/** Keyed on the enrolment, matching how completion and the backfill issue them. */
	private boolean certificateExistsFor(CourseAssignment enrolment) {
		if (enrolment == null) {
			return false;
		}
		return certificateRepository
				.findFirstBySourceTypeAndSourceId("COURSE_ASSIGNMENT", enrolment.getId())
				.isPresent();
	}

	private CompletionRequirementDto enrolmentRequirement(CourseAssignment enrolment) {
		boolean enrolled = enrolment != null && !Boolean.TRUE.equals(enrolment.getAccessRevoked());

		String detail;
		if (enrolled) {
			detail = "You have access to this course.";
		} else if (enrolment == null) {
			detail = "You are not enrolled. Ask an administrator to assign this course to you.";
		} else {
			detail = "Your access was revoked. Ask an administrator to restore it.";
		}

		return new CompletionRequirementDto("enrolment", "Enrolled on this course", enrolled, detail);
	}

	private CompletionRequirementDto progressRequirement(CourseAssignment enrolment) {
		int progress = enrolment == null || enrolment.getProgress() == null ? 0 : enrolment.getProgress();
		boolean met = progress >= 100;

		return new CompletionRequirementDto(
				"progress",
				"Work through every lesson",
				met,
				met ? "All lessons complete." : progress + "% complete. Open the remaining lessons to finish."
		);
	}

	/** One requirement per module that actually has questions. */
	private List<CompletionRequirementDto> quizRequirements(Course course, UUID learnerId) {
		List<CompletionRequirementDto> requirements = new ArrayList<>();
		if (course.getModules() == null) {
			return requirements;
		}

		for (Module module : course.getModules()) {
			if (module.getQuestions() == null || module.getQuestions().isEmpty()) {
				continue;
			}

			List<QuizAttempt> attempts = quizAttemptRepository
					.findByLearnerIdAndCourseIdAndModuleIdOrderByAttemptNumberAsc(
							learnerId, course.getId(), module.getId().toString());

			boolean passed = attempts.stream().anyMatch(a -> Boolean.TRUE.equals(a.getPassed()));

			String detail;
			if (passed) {
				detail = "Passed.";
			} else if (attempts.isEmpty()) {
				detail = "Not attempted yet.";
			} else {
				int best = attempts.stream().map(QuizAttempt::getScore).max(Integer::compareTo).orElse(0);
				detail = "Best score so far " + best + "%. Retake the quiz to pass it.";
			}

			requirements.add(new CompletionRequirementDto(
					"quiz:" + module.getId(),
					"Pass the quiz in " + module.getTitle(),
					passed,
					detail
			));
		}

		return requirements;
	}

	/** Rolled into one row, so a course with ten tasks does not produce ten entries. */
	private Optional<CompletionRequirementDto> assignmentRequirement(UUID courseId, UUID learnerId) {
		List<Assignment> courseAssignments =
				assignmentRepository.findByCourseIdOrderByOrderIndexAscCreatedAtAsc(courseId);

		if (courseAssignments.isEmpty()) {
			return Optional.empty();
		}

		long outstanding = courseAssignments.stream()
				.filter(assignment -> assignmentSubmissionRepository
						.findByAssignmentIdOrderByCreatedAtAsc(assignment.getId())
						.stream()
						.filter(submission -> learnerId.equals(submission.getLearnerId()))
						.noneMatch(submission -> submission.getStatus() == AssignmentSubmissionStatus.SUBMITTED))
				.count();

		return Optional.of(new CompletionRequirementDto(
				"assignments",
				"Submit the course assignments",
				outstanding == 0,
				outstanding == 0
						? "All assignments submitted."
						: outstanding + " assignment" + (outstanding == 1 ? "" : "s") + " still to submit."
		));
	}

	private User currentUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new BadRequestException("You must be signed in to view course progress.");
		}
		return userRepository.findByEmail(authentication.getName())
				.orElseThrow(() -> new NotFoundException("Signed-in user not found"));
	}
}
