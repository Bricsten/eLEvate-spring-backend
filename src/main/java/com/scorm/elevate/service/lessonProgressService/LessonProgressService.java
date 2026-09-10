package com.scorm.elevate.service.lessonProgressService;

import com.scorm.elevate.dtos.lessonProgress.CourseProgressDto;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.lessonProgress.LessonProgress;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.lessonProgressRepository.LessonProgressRepository;
import com.scorm.elevate.repository.quizAttemptRepository.QuizAttemptRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.certificateService.CertificateService;
import com.scorm.elevate.utils.displayNames.DisplayNames;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Records what a learner has finished, and finishes the course for them.
 *
 * <p>Completion used to be something the learner had to claim: a "Mark Complete"
 * button wrote a percentage derived from the lesson's position in the course,
 * capped below 100. Progress therefore moved backwards when revisiting an earlier
 * lesson and could never reach 100 at all, so the course never completed and no
 * certificate was ever issued.
 *
 * <p>Here the lesson rows are the record, the percentage is derived from them,
 * and reaching the end issues the certificate without anyone having to ask.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LessonProgressService {

	private final LessonProgressRepository lessonProgressRepository;
	private final CourseRepository courseRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final QuizAttemptRepository quizAttemptRepository;
	private final UserRepository userRepository;
	private final CertificateService certificateService;
	private final com.scorm.elevate.service.notificationService.NotificationService notificationService;
	private final com.scorm.elevate.repository.profileRepository.ProfileRepository profileRepository;

	/** Marks a lesson finished and returns where that leaves the course. */
	@Transactional
	public CourseProgressDto completeLesson(UUID courseId, UUID lessonId) {
		User learner = currentUser();
		Course course = requireCourse(courseId);

		if (!completableUnitIds(course).contains(lessonId)) {
			throw new BadRequestException("That lesson is not part of this course.");
		}

		// Idempotent: finishing a lesson twice is one fact, not two. Without this a
		// double click would be a duplicate row and inflate the percentage.
		if (lessonProgressRepository.findByLearnerIdAndLessonId(learner.getId(), lessonId).isEmpty()) {
			try {
				lessonProgressRepository.save(LessonProgress.builder()
						.learnerId(learner.getId())
						.courseId(courseId)
						.lessonId(lessonId)
						.build());
			} catch (DataIntegrityViolationException raced) {
				// Two requests arrived together; the unique constraint settled it.
				log.debug("Lesson {} was already recorded for learner {}", lessonId, learner.getId());
			}
		}

		return recompute(course, learner);
	}

	/**
	 * Re-evaluates the course after something other than a lesson changed.
	 *
	 * <p>Course completion requires every unit finished <em>and</em> every quiz
	 * passed, but only {@link #completeLesson} ever recalculated it. When the last
	 * outstanding requirement was the assessment, passing it changed nothing: the
	 * learner had finished every lesson, so there was no further lesson to
	 * complete and therefore no recalculation left to trigger. The course sat at
	 * a hundred percent, never reached COMPLETED, and issued no certificate.
	 */
	@Transactional
	public CourseProgressDto refreshProgress(UUID courseId) {
		return recompute(requireCourse(courseId), currentUser());
	}

	/**
	 * Where the learner stands, settling the record if it has fallen behind.
	 *
	 * <p>Learners who met every requirement before completion was recalculated on
	 * a passing quiz are stranded: they cannot re-attempt a quiz they have already
	 * passed, and they have no lesson left to complete, so nothing would ever
	 * revisit their enrolment. A plain read would report them complete forever
	 * while their enrolment stayed IN_PROGRESS and their certificate was never
	 * issued. Opening the course now settles it.
	 */
	@Transactional
	public CourseProgressDto getProgress(UUID courseId) {
		User learner = currentUser();
		Course course = requireCourse(courseId);
		Set<UUID> completed = completedLessonIds(learner.getId(), courseId);

		if (isBehind(course, learner, completed)) {
			return recompute(course, learner);
		}

		return describe(course, learner, completed, false);
	}

	/** Whether the learner has finished the course but the enrolment does not say so. */
	private boolean isBehind(Course course, User learner, Set<UUID> completed) {
		List<UUID> units = completableUnitIds(course);
		boolean finished = !units.isEmpty()
				                   && completed.containsAll(units)
				                   && allRequiredQuizzesPassed(course, learner.getId());

		if (!finished) {
			return false;
		}

		return courseAssignmentRepository
				       .findByCourseIdAndLearnerId(course.getId(), learner.getId())
				       .map(enrolment -> enrolment.getStatus() != CourseAssignmentStatus.COMPLETED)
				       .orElse(false);
	}

	/**
	 * Recalculates the enrolment from the lesson rows, and completes the course
	 * when nothing is outstanding.
	 */
	private CourseProgressDto recompute(Course course, User learner) {
		Set<UUID> completed = completedLessonIds(learner.getId(), course.getId());
		List<UUID> units = completableUnitIds(course);

		int total = units.size();
		int done = (int) units.stream().filter(completed::contains).count();
		int percent = total == 0 ? 0 : (int) Math.round((done * 100.0) / total);

		boolean quizzesPassed = allRequiredQuizzesPassed(course, learner.getId());
		boolean complete = total > 0 && done == total && quizzesPassed;

		CourseAssignment enrolment = courseAssignmentRepository
				.findByCourseIdAndLearnerId(course.getId(), learner.getId())
				.orElse(null);

		boolean certificateIssued = false;

		if (enrolment != null) {
			enrolment.setProgress(percent);

			if (complete && enrolment.getStatus() != CourseAssignmentStatus.COMPLETED) {
				enrolment.setStatus(CourseAssignmentStatus.COMPLETED);
				enrolment.setCompletedAt(java.time.Instant.now());
				courseAssignmentRepository.save(enrolment);
				certificateIssued = issueCertificate(course, learner, enrolment);
			} else {
				if (percent > 0 && enrolment.getStatus() == CourseAssignmentStatus.ASSIGNED) {
					enrolment.setStatus(CourseAssignmentStatus.IN_PROGRESS);
				}
				courseAssignmentRepository.save(enrolment);
			}
		}

		return describe(course, learner, completed, certificateIssued);
	}

	private CourseProgressDto describe(Course course, User learner, Set<UUID> completed, boolean certificateIssued) {
		List<UUID> units = completableUnitIds(course);
		int total = units.size();
		int done = (int) units.stream().filter(completed::contains).count();

		UUID next = units.stream()
				.filter(unit -> !completed.contains(unit))
				.findFirst()
				.orElse(null);

		boolean complete = total > 0 && done == total && allRequiredQuizzesPassed(course, learner.getId());

		return new CourseProgressDto(
				course.getId(),
				new ArrayList<>(completed),
				done,
				total,
				total == 0 ? 0 : (int) Math.round((done * 100.0) / total),
				complete,
				certificateIssued,
				next
		);
	}

	/**
	 * Issues the certificate for a completed course.
	 *
	 * <p>Keyed on the enrolment so it matches the backfill job and cannot issue a
	 * second certificate for the same completion. A failure here must never undo
	 * the completion itself: the learner has finished the course either way, and
	 * the backfill will pick up the certificate later.
	 */
	private boolean issueCertificate(Course course, User learner, CourseAssignment enrolment) {
		String recipient = resolveRecipientName(learner);
		if (recipient == null || recipient.isBlank()) {
			log.warn("Course {} completed by {} but no name is on file, so no certificate was issued",
					course.getId(), learner.getId());
			return false;
		}

		try {
			LocalDate issueDate = enrolment.getCompletedAt() != null
					? enrolment.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate()
					: LocalDate.now();

			Long minutes = course.getTimeRequirement() != null && course.getTimeRequirement() > 0
					? course.getTimeRequirement()
					: course.getEstimatedDuration();

			certificateService.issueCertificateForCompletion(
					recipient,
					course.getTitle(),
					issueDate,
					minutes,
					learner.getId(),
					"COURSE_ASSIGNMENT",
					enrolment.getId()
			);
			log.info("Issued certificate for course {} to learner {}", course.getId(), learner.getId());

			// Certificates were issued in silence, so a learner had to go looking for
			// the thing they had just earned.
			notificationService.notify(
					learner.getId(),
					com.scorm.elevate.enums.NotificationType.CERTIFICATE_ISSUED,
					"Certificate earned: " + course.getTitle(),
					"You finished the course. Your certificate is ready to download.",
					"/learner"
			);
			return true;
		} catch (Exception error) {
			log.error("Course {} completed by {} but the certificate could not be issued: {}",
					course.getId(), learner.getId(), error.getMessage(), error);
			return false;
		}
	}

	/**
	 * The name to print on the certificate.
	 *
	 * <p>Matches the backfill job's resolution order -- profile name first, then the
	 * account name, then the email's local part -- so a certificate issued here and
	 * one issued by the backfill carry the same name.
	 */
	private String resolveRecipientName(User learner) {
		String email = learner.getEmail() == null ? "" : learner.getEmail().trim();
		if (!email.isBlank()) {
			String profileName = profileRepository.findByEmail(email)
					.map(com.scorm.elevate.entity.profile.Profile::getFullName)
					.map(String::trim)
					.orElse("");
			if (!profileName.isBlank()) {
				return profileName;
			}
		}

		return DisplayNames.joinOrEmailLocalPart(
				learner.getEmail(), learner.getFirstName(), learner.getLastName()
		);
	}

	/** Every module carrying questions must have a passing attempt. */
	private boolean allRequiredQuizzesPassed(Course course, UUID learnerId) {
		if (course.getModules() == null) {
			return true;
		}

		for (Module module : course.getModules()) {
			if (module.getQuestions() == null || module.getQuestions().isEmpty()) {
				continue;
			}

			List<QuizAttempt> attempts = quizAttemptRepository
					.findByLearnerIdAndCourseIdAndModuleIdOrderByAttemptNumberAsc(
							learnerId, course.getId(), module.getId().toString());

			if (attempts.stream().noneMatch(attempt -> Boolean.TRUE.equals(attempt.getPassed()))) {
				return false;
			}
		}
		return true;
	}

	private Set<UUID> completedLessonIds(UUID learnerId, UUID courseId) {
		return lessonProgressRepository.findByLearnerIdAndCourseId(learnerId, courseId).stream()
				.map(LessonProgress::getLessonId)
				.collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
	}

	/**
	 * The units a learner ticks off, in order.
	 *
	 * <p>A module holding lessons is a container, and its lessons are what get
	 * completed. A module with no lessons is itself the unit, which is how every
	 * course authored before lessons existed continues to work.
	 */
	private List<UUID> completableUnitIds(Course course) {
		List<UUID> units = new ArrayList<>();
		if (course.getModules() == null) {
			return units;
		}

		for (Module module : course.getModules()) {
			if (module.getLessons() != null && !module.getLessons().isEmpty()) {
				module.getLessons().forEach(lesson -> units.add(lesson.getId()));
			} else {
				units.add(module.getId());
			}
		}
		return units;
	}

	private Course requireCourse(UUID courseId) {
		return courseRepository.findById(courseId)
				.orElseThrow(() -> new NotFoundException("Course not found: " + courseId));
	}

	private User currentUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new NotFoundException("No authenticated user.");
		}
		return userRepository.findByEmail(authentication.getName())
				.orElseThrow(() -> new NotFoundException("Authenticated user not found: " + authentication.getName()));
	}
}
