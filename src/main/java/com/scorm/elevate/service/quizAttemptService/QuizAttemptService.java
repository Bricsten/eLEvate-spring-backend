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

import com.scorm.elevate.dtos.quizAttempt.QuizQuestionResultDto;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.question.Question;
import com.scorm.elevate.exception.notFoundException.NotFoundException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
	private final com.scorm.elevate.repository.courseRepository.CourseRepository courseRepository;
	private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
	private final UserRepository userRepository;
	private final PlatformSettingService platformSettingService;
	private final LessonProgressService lessonProgressService;
	private final com.scorm.elevate.service.auditService.AuditService auditService;

	/**
	 * Gives one learner their attempts back on one quiz.
	 *
	 * <p>There was no way to do this. A learner who spent their allowance was
	 * locked out of the quiz permanently, and because a course cannot complete
	 * without passing its quizzes, out of finishing the course at all -- while
	 * the player told them in as many words to ask an administrator to reopen it.
	 * The administrator had no way to.
	 *
	 * <p>Deletes the attempts rather than raising the allowance: the allowance is
	 * a platform setting shared by every quiz, and the learner should get the
	 * same number of tries as everybody else rather than a private exception that
	 * nothing later explains.
	 *
	 * <p>Recorded, because giving somebody another go at an assessment is exactly
	 * the kind of decision that should have a name attached to it.
	 */
	@Transactional
	public void resetAttempts(UUID learnerId, UUID courseId, String moduleId) {
		User learner = userRepository.findById(learnerId)
				               .orElseThrow(() -> new NotFoundException("Learner not found: " + learnerId));

		long cleared = quizAttemptRepository
				               .deleteByLearnerIdAndCourseIdAndModuleId(learnerId, courseId, moduleId);

		auditService.record(
				com.scorm.elevate.service.auditService.AuditService.QUIZ_ATTEMPTS_RESET,
				"QUIZ",
				courseId,
				learner.getEmail(),
				"Cleared " + cleared + " attempt(s) on module " + moduleId
		);

		log.info("Reset {} quiz attempt(s) for learner {} on course {} module {}",
				cleared, learner.getEmail(), courseId, moduleId);
	}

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

		// Marked here, from the answers, against the questions in the database. The
		// browser used to compute the score and post it, and the server stored
		// whatever arrived -- so anyone could pass any quiz by sending a hundred.
		List<QuizQuestionResultDto> results = mark(request);
		int total = results.size();
		if (total == 0) {
			throw new BadRequestException("This quiz has no questions to mark.");
		}

		int correct = (int) results.stream().filter(QuizQuestionResultDto::correct).count();
		int score = (int) Math.round((correct * 100.0) / total);

		QuizAttempt attempt = QuizAttempt.builder()
				.courseId(request.courseId())
				.moduleId(request.moduleId())
				.learnerId(learnerId)
				.attemptNumber(existing.size() + 1)
				.score(score)
				.passed(score >= passingScore)
				.answersJson(writeAnswers(results))
				.build();

		quizAttemptRepository.save(attempt);
		log.info("Recorded quiz attempt {} for learner {} on module {} (score {})",
				attempt.getAttemptNumber(), learnerId, request.moduleId(), score);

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

	/**
	 * Marks the answers against the questions on record.
	 *
	 * <p>Questions the learner did not answer count as wrong rather than being
	 * skipped, so leaving the paper blank cannot produce a pass on a technicality.
	 */
	private List<QuizQuestionResultDto> mark(QuizAttemptRequestDto request) {
		Course course = courseRepository.findById(request.courseId())
				                .orElseThrow(() -> new NotFoundException("Course not found with id: " + request.courseId()));

		Module module = course.getModules() == null ? null : course.getModules().stream()
				                                                      .filter(item -> item.getId().toString().equals(request.moduleId()))
				                                                      .findFirst()
				                                                      .orElse(null);

		if (module == null || module.getQuestions() == null || module.getQuestions().isEmpty()) {
			return List.of();
		}

		Map<UUID, String> chosen = new HashMap<>();
		if (request.answers() != null) {
			request.answers().stream()
					.filter(answer -> answer != null && answer.questionId() != null)
					.forEach(answer -> chosen.put(answer.questionId(), answer.selectedOption()));
		}

		List<QuizQuestionResultDto> results = new ArrayList<>();
		for (Question question : module.getQuestions()) {
			String selected = chosen.get(question.getId());
			boolean correct = selected != null
					                  && question.getCorrectAnswer() != null
					                  && selected.trim().equalsIgnoreCase(question.getCorrectAnswer().trim());

			results.add(new QuizQuestionResultDto(
					question.getId(),
					question.getQuestionText(),
					selected,
					correct,
					question.getCorrectAnswer()
			));
		}
		return results;
	}

	private String writeAnswers(List<QuizQuestionResultDto> results) {
		try {
			return objectMapper.writeValueAsString(results);
		} catch (Exception serialisation) {
			// The attempt itself matters more than being able to review it later.
			log.warn("Could not store the answers for this attempt: {}", serialisation.getMessage());
			return null;
		}
	}

	/**
	 * The breakdown of the last attempt.
	 *
	 * <p>The correct answer is withheld while the learner can still retry: handing
	 * it over between attempts turns a retake into a copying exercise.
	 */
	private List<QuizQuestionResultDto> lastAttemptResults(List<QuizAttempt> attempts, boolean revealAnswers) {
		if (attempts.isEmpty()) {
			return List.of();
		}

		String json = attempts.get(attempts.size() - 1).getAnswersJson();
		if (json == null || json.isBlank()) {
			return List.of();
		}

		try {
			List<QuizQuestionResultDto> stored = objectMapper.readValue(
					json, new com.fasterxml.jackson.core.type.TypeReference<List<QuizQuestionResultDto>>() {}
			);

			if (revealAnswers) {
				return stored;
			}
			return stored.stream()
					       .map(result -> new QuizQuestionResultDto(
							       result.questionId(), result.questionText(),
							       result.selectedOption(), result.correct(), null
					       ))
					       .toList();
		} catch (Exception unreadable) {
			log.warn("Stored answers could not be read back: {}", unreadable.getMessage());
			return List.of();
		}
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

		boolean locked = !passed && remaining == 0;

		return new QuizAttemptStateDto(
				used, allowed, remaining, passed, locked, lastScore, passingScore,
				// Once they have passed or run out of tries there is nothing left to
				// protect, and seeing the right answer is how they learn from it.
				lastAttemptResults(attempts, passed || locked),
				attempts.stream()
						.map(attempt -> new com.scorm.elevate.dtos.quizAttempt.QuizAttemptHistoryEntryDto(
								attempt.getAttemptNumber() == null ? 0 : attempt.getAttemptNumber(),
								attempt.getScore(),
								Boolean.TRUE.equals(attempt.getPassed()),
								attempt.getCreatedAt()
						))
						.toList()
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
