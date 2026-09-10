package com.scorm.elevate.quiz;

import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.dtos.quizAttempt.QuizAttemptRequestDto;
import com.scorm.elevate.dtos.quizAttempt.QuizAttemptStateDto;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.quizAttemptRepository.QuizAttemptRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.lessonProgressService.LessonProgressService;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import com.scorm.elevate.service.quizAttemptService.QuizAttemptService;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * The attempt limit is only meaningful if the server enforces it: the browser
 * copy is defeated by a page refresh.
 */
class QuizAttemptServiceTest {

	private static final UUID COURSE_ID = UUID.randomUUID();
	private static final String MODULE_ID = "module-1";

	private List<QuizAttempt> saved;
	private QuizAttemptService service;
	private LessonProgressService lessonProgress;

	@BeforeEach
	void setUp() {
		saved = new ArrayList<>();

		QuizAttemptRepository attemptRepository = mock(QuizAttemptRepository.class);
		when(attemptRepository.findByLearnerIdAndCourseIdAndModuleIdOrderByAttemptNumberAsc(
				any(), eq(COURSE_ID), eq(MODULE_ID))).thenAnswer(invocation -> List.copyOf(saved));
		when(attemptRepository.save(any(QuizAttempt.class))).thenAnswer(invocation -> {
			QuizAttempt attempt = invocation.getArgument(0);
			saved.add(attempt);
			return attempt;
		});

		User learner = new User();
		learner.setId(UUID.randomUUID());
		learner.setEmail("learner@example.com");
		UserRepository userRepository = mock(UserRepository.class);
		when(userRepository.findByEmail("learner@example.com")).thenReturn(Optional.of(learner));

		PlatformSettingService settings = mock(PlatformSettingService.class);
		when(settings.getInt(eq(SettingKeys.DEFAULT_MAX_ATTEMPTS), anyInt())).thenReturn(3);
		when(settings.getInt(eq(SettingKeys.DEFAULT_PASSING_SCORE), anyInt())).thenReturn(80);
		when(settings.getInt(anyString(), anyInt()))
				.thenAnswer(invocation -> invocation.getArgument(1, Integer.class));
		when(settings.getInt(eq(SettingKeys.DEFAULT_MAX_ATTEMPTS), anyInt())).thenReturn(3);
		when(settings.getInt(eq(SettingKeys.DEFAULT_PASSING_SCORE), anyInt())).thenReturn(80);

		lessonProgress = mock(LessonProgressService.class);

		service = new QuizAttemptService(attemptRepository, userRepository, settings, lessonProgress);

		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken("learner@example.com", null, List.of())
		);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private QuizAttemptStateDto attempt(int score) {
		return service.recordAttempt(new QuizAttemptRequestDto(COURSE_ID, MODULE_ID, score));
	}

	@Test
	void countsAttemptsAndReportsWhatRemains() {
		QuizAttemptStateDto first = attempt(40);

		assertThat(first.attemptsUsed()).isEqualTo(1);
		assertThat(first.attemptsRemaining()).isEqualTo(2);
		assertThat(first.passed()).isFalse();
		assertThat(first.locked()).isFalse();
	}

	@Test
	void marksTheQuizPassedOnceTheScoreReachesTheThreshold() {
		attempt(40);
		QuizAttemptStateDto second = attempt(85);

		assertThat(second.passed()).isTrue();
		assertThat(second.lastScore()).isEqualTo(85);
	}

	@Test
	void refusesFurtherAttemptsOnceTheAllowanceIsSpent() {
		attempt(10);
		attempt(20);
		QuizAttemptStateDto third = attempt(30);

		assertThat(third.locked()).isTrue();
		assertThat(third.attemptsRemaining()).isZero();

		// This is the case a page refresh used to defeat.
		assertThatThrownBy(() -> attempt(90))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("all 3 attempts");
	}

	@Test
	void refusesToSpendAnAttemptOnAQuizAlreadyPassed() {
		attempt(90);

		assertThatThrownBy(() -> attempt(95))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("already passed");
	}

	@Test
	void numbersAttemptsSequentially() {
		attempt(10);
		attempt(20);

		assertThat(saved).extracting(QuizAttempt::getAttemptNumber).containsExactly(1, 2);
	}

	@Test
	void reportsAnUntouchedQuizAsFullyAvailable() {
		QuizAttemptStateDto state = service.getState(COURSE_ID, MODULE_ID);

		assertThat(state.attemptsUsed()).isZero();
		assertThat(state.attemptsRemaining()).isEqualTo(3);
		assertThat(state.locked()).isFalse();
		assertThat(state.lastScore()).isNull();
	}

	@Test
	void requiresAnAuthenticatedLearner() {
		SecurityContextHolder.clearContext();

		assertThatThrownBy(() -> attempt(50)).isInstanceOf(BadRequestException.class);
	}

	@Test
	void passingTheQuizReEvaluatesTheCourse() {
		// Completion needs every unit finished AND every quiz passed, but only
		// completing a lesson used to recalculate it. When the assessment was the
		// last thing outstanding the learner passed it and the course still never
		// reached COMPLETED -- there was no lesson left to complete, so nothing
		// ever triggered the recalculation. This is that blocker.
		attempt(90);

		verify(lessonProgress).refreshProgress(COURSE_ID);
	}

	@Test
	void failingTheQuizDoesNotCompleteAnything() {
		attempt(40);

		verify(lessonProgress, never()).refreshProgress(any());
	}

	@Test
	void aRecordedAttemptStandsEvenIfTheRecalculationFails() {
		// The attempt is the learner's, and losing it because completion could not
		// be recalculated would cost them one of three tries.
		when(lessonProgress.refreshProgress(any())).thenThrow(new IllegalStateException("boom"));

		QuizAttemptStateDto state = attempt(90);

		assertThat(saved).hasSize(1);
		assertThat(state.passed()).isTrue();
	}
}
