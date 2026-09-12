package com.scorm.elevate.service.learnerLessonStateService;

import com.scorm.elevate.dtos.learnerLessonState.LearnerLessonStateDto;
import com.scorm.elevate.dtos.learnerLessonState.ResumePointDto;
import com.scorm.elevate.dtos.learnerLessonState.UpdateLearnerLessonStateRequest;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseLesson.CourseLesson;
import com.scorm.elevate.entity.learnerLessonState.LearnerLessonState;
import com.scorm.elevate.entity.lessonProgress.LessonProgress;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.learnerLessonStateRepository.LearnerLessonStateRepository;
import com.scorm.elevate.repository.lessonProgressRepository.LessonProgressRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Leaving a course mid-lesson used to lose the video position and any note being
 * written, and reopening it landed at the top with no sign of where the learner
 * had been.
 */
class LearnerLessonStateServiceTest {

	private static final UUID COURSE_ID = UUID.randomUUID();
	private static final UUID LESSON_ONE = UUID.randomUUID();
	private static final UUID LESSON_TWO = UUID.randomUUID();

	private LearnerLessonStateRepository stateRepository;
	private LessonProgressRepository progressRepository;
	private LearnerLessonStateService service;
	private User learner;
	private final List<LearnerLessonState> saved = new ArrayList<>();

	private static CourseLesson lesson(UUID id, String title) {
		CourseLesson lesson = new CourseLesson();
		lesson.setId(id);
		lesson.setTitle(title);
		return lesson;
	}

	@BeforeEach
	void setUp() {
		saved.clear();

		learner = new User();
		learner.setId(UUID.randomUUID());
		learner.setEmail("learner@example.com");

		Module module = new Module();
		module.setId(UUID.randomUUID());
		module.setTitle("Foundations");
		module.setLessons(List.of(lesson(LESSON_ONE, "Welcome"), lesson(LESSON_TWO, "Assets")));

		Course course = new Course();
		course.setId(COURSE_ID);
		course.setTitle("My First Course");
		course.setModules(List.of(module));

		CourseRepository courseRepository = mock(CourseRepository.class);
		when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));

		UserRepository userRepository = mock(UserRepository.class);
		when(userRepository.findByEmail("learner@example.com")).thenReturn(Optional.of(learner));

		stateRepository = mock(LearnerLessonStateRepository.class);
		when(stateRepository.save(any(LearnerLessonState.class))).thenAnswer(invocation -> {
			LearnerLessonState state = invocation.getArgument(0);
			saved.add(state);
			return state;
		});
		when(stateRepository.findByLearnerIdAndLessonId(any(), any())).thenReturn(Optional.empty());

		progressRepository = mock(LessonProgressRepository.class);
		when(progressRepository.findByLearnerIdAndCourseId(any(), eq(COURSE_ID))).thenReturn(List.of());

		service = new LearnerLessonStateService(
				stateRepository, progressRepository, courseRepository, userRepository
		);

		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken("learner@example.com", null, List.of())
		);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private LearnerLessonState existing(int position, String note) {
		LearnerLessonState state = LearnerLessonState.builder()
				                           .learnerId(learner.getId())
				                           .courseId(COURSE_ID)
				                           .lessonId(LESSON_ONE)
				                           .note(note)
				                           .bookmarked(false)
				                           .lastPositionSeconds(position)
				                           .build();
		when(stateRepository.findByLearnerIdAndLessonId(learner.getId(), LESSON_ONE))
				.thenReturn(Optional.of(state));
		return state;
	}

	@Test
	void savingAPositionDoesNotEraseTheNoteBeingWritten() {
		// The player saves a position every few seconds. If an omitted note meant
		// "clear it", typing a note would delete itself on the next tick.
		existing(0, "Ask about asset mapping");

		LearnerLessonStateDto result = service.update(
				COURSE_ID, LESSON_ONE, new UpdateLearnerLessonStateRequest(null, null, 42, null)
		);

		assertThat(result.note()).isEqualTo("Ask about asset mapping");
		assertThat(result.lastPositionSeconds()).isEqualTo(42);
	}

	@Test
	void savingANoteDoesNotResetThePosition() {
		existing(120, null);

		LearnerLessonStateDto result = service.update(
				COURSE_ID, LESSON_ONE, new UpdateLearnerLessonStateRequest("My note", null, null, null)
		);

		assertThat(result.lastPositionSeconds()).isEqualTo(120);
		assertThat(result.note()).isEqualTo("My note");
	}

	@Test
	void aStalePositionCannotSendTheLearnerBackwards() {
		// A save that was in flight while the learner kept watching, or a player
		// reporting 0 mid-seek, must not throw away where they actually are.
		existing(300, null);

		LearnerLessonStateDto result = service.update(
				COURSE_ID, LESSON_ONE, new UpdateLearnerLessonStateRequest(null, null, 5, null)
		);

		assertThat(result.lastPositionSeconds()).isEqualTo(300);
	}

	@Test
	void anEmptyNoteStillClearsTheNote() {
		// Null means "unchanged", but a learner deleting their note sends "".
		existing(0, "old note");

		LearnerLessonStateDto result = service.update(
				COURSE_ID, LESSON_ONE, new UpdateLearnerLessonStateRequest("", null, null, null)
		);

		assertThat(result.note()).isEmpty();
	}

	@Test
	void aLessonFromAnotherCourseIsRefused() {
		assertThatThrownBy(() -> service.update(
				COURSE_ID, UUID.randomUUID(), new UpdateLearnerLessonStateRequest(null, null, 10, null)
		)).isInstanceOf(BadRequestException.class);
	}

	@Test
	void resumeReturnsTheLessonLastWorkedOn() {
		// Built first: calling a stubbing helper inside thenReturn(...) leaves
		// Mockito with an unfinished stub and fails the whole test class.
		LearnerLessonState state = existing(90, null);
		when(stateRepository.findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(learner.getId(), COURSE_ID))
				.thenReturn(Optional.of(state));

		ResumePointDto resume = service.resumePoint(COURSE_ID).orElseThrow();

		assertThat(resume.lessonId()).isEqualTo(LESSON_ONE);
		assertThat(resume.lessonTitle()).isEqualTo("Welcome");
		assertThat(resume.moduleTitle()).isEqualTo("Foundations");
		assertThat(resume.lastPositionSeconds()).isEqualTo(90);
	}

	@Test
	void resumeSkipsPastALessonAlreadyFinished() {
		// Sending someone back to a lesson they completed is the same dead end as
		// sending them to the top of the course.
		LearnerLessonState state = existing(90, null);
		when(stateRepository.findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(learner.getId(), COURSE_ID))
				.thenReturn(Optional.of(state));
		when(progressRepository.findByLearnerIdAndCourseId(learner.getId(), COURSE_ID))
				.thenReturn(List.of(LessonProgress.builder()
						                    .learnerId(learner.getId())
						                    .courseId(COURSE_ID)
						                    .lessonId(LESSON_ONE)
						                    .build()));

		ResumePointDto resume = service.resumePoint(COURSE_ID).orElseThrow();

		assertThat(resume.lessonId()).isEqualTo(LESSON_TWO);
		assertThat(resume.lastPositionSeconds()).isZero();
	}

	@Test
	void aFinishedCourseHasNothingToResume() {
		when(stateRepository.findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(learner.getId(), COURSE_ID))
				.thenReturn(Optional.empty());
		when(progressRepository.findByLearnerIdAndCourseId(learner.getId(), COURSE_ID))
				.thenReturn(List.of(
						LessonProgress.builder().learnerId(learner.getId()).courseId(COURSE_ID).lessonId(LESSON_ONE).build(),
						LessonProgress.builder().learnerId(learner.getId()).courseId(COURSE_ID).lessonId(LESSON_TWO).build()
				));

		assertThat(service.resumePoint(COURSE_ID)).isEmpty();
	}

	@Test
	void aLearnerWhoHasNotStartedResumesAtTheFirstLesson() {
		when(stateRepository.findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(learner.getId(), COURSE_ID))
				.thenReturn(Optional.empty());

		ResumePointDto resume = service.resumePoint(COURSE_ID).orElseThrow();

		assertThat(resume.lessonId()).isEqualTo(LESSON_ONE);
	}
}
