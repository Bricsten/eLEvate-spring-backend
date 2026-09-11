package com.scorm.elevate.service.learnerLibraryService;

import com.scorm.elevate.dtos.learnerLibrary.ContinueLearningDto;
import com.scorm.elevate.dtos.learnerLibrary.LearnerNoteDto;
import com.scorm.elevate.dtos.learnerLibrary.LearningActivityDto;
import com.scorm.elevate.entity.certificate.Certificate;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.courseLesson.CourseLesson;
import com.scorm.elevate.entity.learnerLessonState.LearnerLessonState;
import com.scorm.elevate.entity.lessonProgress.LessonProgress;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.certificateRepository.CertificateRepository;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.learnerLessonStateRepository.LearnerLessonStateRepository;
import com.scorm.elevate.repository.lessonProgressRepository.LessonProgressRepository;
import com.scorm.elevate.repository.quizAttemptRepository.QuizAttemptRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * A learner's own material, gathered across every course they are on.
 *
 * <p>Everything here already existed per-course and could only be reached from
 * inside the course it belonged to. Notes were written into a course and could
 * not be read anywhere else, so revising meant reopening each course in turn to
 * find what you had written in it. Resume worked the same way: it knew where to
 * put you back, but you had to open the course to use it, which is the step you
 * wanted help with. And nothing anywhere showed a learner what they had actually
 * done -- only a percentage, and a certificate at the end.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LearnerLibraryService {

	/** Enough to be a record without being a data export. */
	private static final int MAX_ACTIVITY = 100;

	private final LearnerLessonStateRepository stateRepository;
	private final LessonProgressRepository lessonProgressRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final QuizAttemptRepository quizAttemptRepository;
	private final CertificateRepository certificateRepository;
	private final CourseRepository courseRepository;
	private final UserRepository userRepository;

	/**
	 * Every note and bookmark this learner has, anywhere.
	 *
	 * <p>State rows with neither a note nor a bookmark are left out: a saved video
	 * position is how the player remembers where you were, not something you
	 * wrote, and listing them would bury the notes among every lesson opened.
	 */
	@Transactional(readOnly = true)
	public List<LearnerNoteDto> listNotes() {
		User learner = currentUser();

		List<LearnerLessonState> states = stateRepository
				.findByLearnerIdOrderByLastSeenAtDesc(learner.getId())
				.stream()
				.filter(state -> Boolean.TRUE.equals(state.getBookmarked())
						|| (state.getNote() != null && !state.getNote().isBlank()))
				.toList();

		if (states.isEmpty()) {
			return List.of();
		}

		Map<UUID, Course> courses = coursesById(states.stream().map(LearnerLessonState::getCourseId).toList());

		List<LearnerNoteDto> notes = new ArrayList<>();
		for (LearnerLessonState state : states) {
			Course course = courses.get(state.getCourseId());
			if (course == null) {
				// The course was deleted; the note has nothing left to point at.
				continue;
			}

			LessonLocation location = locate(course, state.getLessonId());
			notes.add(new LearnerNoteDto(
					course.getId(),
					course.getTitle(),
					state.getLessonId(),
					location.lessonTitle(),
					location.moduleTitle(),
					state.getNote(),
					Boolean.TRUE.equals(state.getBookmarked()),
					state.getLastPositionSeconds() == null ? 0 : state.getLastPositionSeconds(),
					state.getLastSeenAt()
			));
		}

		return notes;
	}

	/**
	 * The courses this learner is part-way through, readiest first.
	 *
	 * <p>Ordered by when they were last touched rather than when they were
	 * assigned: the thing you were doing an hour ago is the thing you mean to
	 * carry on with.
	 */
	@Transactional(readOnly = true)
	public List<ContinueLearningDto> listContinue() {
		User learner = currentUser();

		List<CourseAssignment> active = courseAssignmentRepository
				.findByLearnerIdOrderByCreatedAtDesc(learner.getId())
				.stream()
				.filter(assignment -> !Boolean.TRUE.equals(assignment.getAccessRevoked()))
				.filter(assignment -> assignment.getStatus() != CourseAssignmentStatus.COMPLETED)
				.toList();

		if (active.isEmpty()) {
			return List.of();
		}

		Map<UUID, Course> courses = coursesById(active.stream().map(CourseAssignment::getCourseId).toList());

		List<ContinueLearningDto> entries = new ArrayList<>();
		for (CourseAssignment assignment : active) {
			Course course = courses.get(assignment.getCourseId());
			if (course == null) {
				continue;
			}

			Optional<LearnerLessonState> state = stateRepository
					.findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(learner.getId(), course.getId());

			// Untouched courses are not "continue" -- they are "start" -- and are
			// already on the dashboard as assignments.
			if (state.isEmpty()) {
				continue;
			}

			LearnerLessonState last = state.get();
			LessonLocation location = locate(course, last.getLessonId());

			entries.add(new ContinueLearningDto(
					course.getId(),
					course.getTitle(),
					course.getThumbnail(),
					last.getLessonId(),
					location.lessonTitle(),
					location.moduleTitle(),
					last.getLastPositionSeconds() == null ? 0 : last.getLastPositionSeconds(),
					assignment.getProgress() == null ? 0 : assignment.getProgress(),
					assignment.getDueDate(),
					last.getLastSeenAt()
			));
		}

		entries.sort(Comparator.comparing(
				ContinueLearningDto::lastSeenAt,
				Comparator.nullsLast(Comparator.<java.time.Instant>reverseOrder())
		));

		return entries;
	}

	/**
	 * What this learner has done, newest first.
	 *
	 * <p>Assembled from the records that already existed rather than written as it
	 * happens: a separate activity log would be a second source of truth about
	 * things progress and attempts already know, and would start empty for every
	 * learner who has been here since before it was added.
	 */
	@Transactional(readOnly = true)
	public List<LearningActivityDto> listActivity() {
		User learner = currentUser();
		List<LearningActivityDto> activity = new ArrayList<>();

		List<LessonProgress> completions = lessonProgressRepository
				.findByLearnerIdOrderByCompletedAtDesc(learner.getId(), Limit.of(MAX_ACTIVITY));

		List<QuizAttempt> attempts = quizAttemptRepository
				.findByLearnerIdOrderByCreatedAtDesc(learner.getId(), Limit.of(MAX_ACTIVITY));

		List<UUID> courseIds = new ArrayList<>();
		completions.forEach(item -> courseIds.add(item.getCourseId()));
		attempts.forEach(item -> courseIds.add(item.getCourseId()));
		Map<UUID, Course> courses = coursesById(courseIds);

		for (LessonProgress completion : completions) {
			Course course = courses.get(completion.getCourseId());
			if (course == null) {
				continue;
			}

			LessonLocation location = locate(course, completion.getLessonId());
			activity.add(new LearningActivityDto(
					"LESSON_COMPLETED",
					completion.getCompletedAt(),
					location.lessonTitle(),
					location.moduleTitle(),
					course.getId(),
					course.getTitle(),
					"/course/" + course.getId() + "/lesson/" + completion.getLessonId()
			));
		}

		for (QuizAttempt attempt : attempts) {
			Course course = courses.get(attempt.getCourseId());
			if (course == null) {
				continue;
			}

			boolean passed = Boolean.TRUE.equals(attempt.getPassed());
			activity.add(new LearningActivityDto(
					passed ? "QUIZ_PASSED" : "QUIZ_FAILED",
					attempt.getCreatedAt(),
					moduleTitle(course, attempt.getModuleId()),
					"Attempt " + attempt.getAttemptNumber()
							+ (attempt.getScore() == null ? "" : " — scored " + attempt.getScore() + "%"),
					course.getId(),
					course.getTitle(),
					"/course/" + course.getId()
			));
		}

		for (Certificate certificate : certificateRepository.findAllByLearnerIdOrderByCreatedAtDesc(learner.getId())) {
			activity.add(new LearningActivityDto(
					"CERTIFICATE_ISSUED",
					certificate.getCreatedAt(),
					certificate.getCourseName(),
					"Certificate " + certificate.getCertificateNumber(),
					null,
					certificate.getCourseName(),
					"/verify/" + certificate.getCertificateNumber()
			));
		}

		activity.sort(Comparator.comparing(
				LearningActivityDto::occurredAt,
				Comparator.nullsLast(Comparator.<java.time.Instant>reverseOrder())
		));

		return activity.size() > MAX_ACTIVITY ? activity.subList(0, MAX_ACTIVITY) : activity;
	}

	/** Where a lesson sits, or placeholders when it has since been removed. */
	private LessonLocation locate(Course course, UUID lessonId) {
		if (lessonId != null && course.getModules() != null) {
			for (Module module : course.getModules()) {
				if (module.getLessons() == null) {
					continue;
				}
				for (CourseLesson lesson : module.getLessons()) {
					if (lessonId.equals(lesson.getId())) {
						return new LessonLocation(lesson.getTitle(), module.getTitle());
					}
				}
			}
		}
		return new LessonLocation("This lesson has been removed", course.getTitle());
	}

	/** Quiz attempts key their module by string id, as the player sends it. */
	private String moduleTitle(Course course, String moduleId) {
		if (moduleId != null && course.getModules() != null) {
			for (Module module : course.getModules()) {
				if (module.getId() != null && module.getId().toString().equals(moduleId)) {
					return module.getTitle();
				}
			}
		}
		return course.getTitle();
	}

	private Map<UUID, Course> coursesById(List<UUID> ids) {
		List<UUID> distinct = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
		if (distinct.isEmpty()) {
			return Map.of();
		}

		Map<UUID, Course> byId = new HashMap<>();
		courseRepository.findAllById(distinct).forEach(course -> byId.put(course.getId(), course));
		return byId;
	}

	private User currentUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new NotFoundException("No authenticated user.");
		}
		return userRepository.findByEmail(authentication.getName())
				       .orElseThrow(() -> new NotFoundException("Authenticated user not found."));
	}

	private record LessonLocation(String lessonTitle, String moduleTitle) {}
}
