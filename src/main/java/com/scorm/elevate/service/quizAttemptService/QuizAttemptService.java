package com.scorm.elevate.service.quizAttemptService;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.dtos.quizAttempt.QuizAttemptRequestDto;
import com.scorm.elevate.dtos.quizAttempt.QuizAttemptStateDto;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.quizAttemptRepository.QuizAttemptRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.lessonProgressService.LessonProgressService;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Records quiz attempts and enforces the configured attempt limit.
 *
 * <p>The limit previously lived only in the browser, where reloading the page
 * reset it. Attempts are recorded here so the limit survives a refresh, a new
 * device, and the developer console.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuizAttemptService {

	private static final int DEFAULT_MAX_ATTEMPTS = 3;
	private static final int DEFAULT_PASSING_SCORE = 80;

	private final QuizAttemptRepository quizAttemptRepository;
	private final UserRepository userRepository;
	private final PlatformSettingService platformSettingService;
	private final LessonProgressService lessonProgressService;

	@Transactional(readOnly = true)
	public QuizAttemptStateDto getState(UUID courseId, String moduleId) {
		return describe(loadAttempts(currentLearnerId(), courseId, moduleId));
	}

	/**
	 * Records an attempt and returns the learner's new standing.
	 *
	 * <p>Refuses once the allowance is spent, and once the learner has passed:
	 * re-submitting a passed quiz would otherwise consume attempts for nothing.
	 */
	@Transactional
	public QuizAttemptStateDto recordAttempt(QuizAttemptRequestDto request) {
		UUID learnerId = currentLearnerId();
		List<QuizAttempt> existing = loadAttempts(learnerId, request.courseId(), request.moduleId());
		QuizAttemptStateDto state = describe(existing);

		if (state.passed()) {
			throw new BadRequestException("You have already passed this quiz.");
		}
		if (state.locked()) {
			throw new BadRequestException(
					"You have used all " + state.attemptsAllowed() + " attempts for this quiz."
			);
		}

		int passingScore = state.passingScore();
		QuizAttempt attempt = QuizAttempt.builder()
				.courseId(request.courseId())
				.moduleId(request.moduleId())
				.learnerId(learnerId)
				.attemptNumber(existing.size() + 1)
				.score(request.score())
				.passed(request.score() >= passingScore)
				.build();

		quizAttemptRepository.save(attempt);
		log.info("Recorded quiz attempt {} for learner {} on module {} (score {})",
				attempt.getAttemptNumber(), learnerId, request.moduleId(), request.score());

		if (Boolean.TRUE.equals(attempt.getPassed())) {
			// Passing the assessment can be the last thing a course was waiting for.
			// Nothing else recalculates completion, so without this the learner
			// finishes every lesson, passes the quiz, and the course still never
			// reaches COMPLETED -- no certificate, and no way forward.
			try {
				lessonProgressService.refreshProgress(request.courseId());
			} catch (RuntimeException failure) {
				// The attempt is recorded and must stand; completion is recalculated
				// again on the next progress read.
				log.error("Could not re-evaluate course {} after a passing attempt: {}",
						request.courseId(), failure.getMessage());
			}
		}

		return describe(loadAttempts(learnerId, request.courseId(), request.moduleId()));
	}

	private List<QuizAttempt> loadAttempts(UUID learnerId, UUID courseId, String moduleId) {
		return quizAttemptRepository
				.findByLearnerIdAndCourseIdAndModuleIdOrderByAttemptNumberAsc(learnerId, courseId, moduleId);
	}

	private QuizAttemptStateDto describe(List<QuizAttempt> attempts) {
		int allowed = Math.max(1, platformSettingService.getInt(
				SettingKeys.DEFAULT_MAX_ATTEMPTS, DEFAULT_MAX_ATTEMPTS));
		int passingScore = platformSettingService.getInt(
				SettingKeys.DEFAULT_PASSING_SCORE, DEFAULT_PASSING_SCORE);

		boolean passed = attempts.stream().anyMatch(attempt -> Boolean.TRUE.equals(attempt.getPassed()));
		int used = attempts.size();
		int remaining = Math.max(0, allowed - used);
		Integer lastScore = attempts.isEmpty() ? null : attempts.get(attempts.size() - 1).getScore();

		return new QuizAttemptStateDto(
				used, allowed, remaining, passed, !passed && remaining == 0, lastScore, passingScore
		);
	}

	private UUID currentLearnerId() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new BadRequestException("You must be signed in to take a quiz.");
		}

		User user = userRepository.findByEmail(authentication.getName())
				.orElseThrow(() -> new NotFoundException("Signed-in user not found"));
		return user.getId();
	}
}
