package com.scorm.elevate.service.chatService;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseLesson.CourseLesson;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.quiz.Quiz;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.learnerLessonState.LearnerLessonState;
import com.scorm.elevate.entity.lessonProgress.LessonProgress;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.learnerLessonStateRepository.LearnerLessonStateRepository;
import com.scorm.elevate.repository.lessonProgressRepository.LessonProgressRepository;
import com.scorm.elevate.repository.quizAttemptRepository.QuizAttemptRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import org.springframework.security.core.context.SecurityContextHolder;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Describes a course to the assistant in plain text.
 *
 * <p>Without this the assistant received the course <em>title</em> and nothing
 * else, so when a learner asked how the course was structured it answered with
 * a plausible invention: six modules, a final assessment and a certificate
 * download, for a course that has one module and one video. A learner has no
 * way to tell that apart from the truth, and would go looking for material that
 * does not exist.
 *
 * <p>Read in its own read-only transaction: the caller makes a network call to
 * the model that can take a minute, and a database transaction must not be held
 * open across it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CourseOutlineService {

	/** Enough to describe a real course, small enough not to crowd out the conversation. */
	private static final int MAX_MODULES = 30;
	private static final int MAX_LESSONS_PER_MODULE = 40;

	/**
	 * How much of a lesson's own text the assistant is given.
	 *
	 * <p>Generous for the lesson the learner is actually on, because "explain\n* this" is the commonest question and answering it needs the words. Other
	 * lessons stay as titles: the whole course would crowd out the conversation
	 * and most of it is not what was asked about.
	 */
	private static final int CURRENT_LESSON_CHARS = 6000;
	private static final int NEIGHBOUR_LESSON_CHARS = 700;

	private final CourseRepository courseRepository;
	private final LessonProgressRepository lessonProgressRepository;
	private final QuizAttemptRepository quizAttemptRepository;
	private final LearnerLessonStateRepository learnerLessonStateRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final UserRepository userRepository;
	private final PlatformSettingService platformSettingService;

	/**
	 * The actual contents of a course, or null when it cannot be identified.
	 *
	 * @param contextId a course id, or the {@code courseId:lessonId} pair the
	 *                  lesson player sends
	 */
	@Transactional(readOnly = true)
	public String describe(String contextId) {
		UUID courseId = parseCourseId(contextId);
		if (courseId == null) {
			return null;
		}

		UUID lessonId = parseLessonId(contextId);

		return courseRepository.findById(courseId)
				       .map(course -> {
					       StringBuilder out = new StringBuilder(render(course, lessonId));
					       currentLearner().ifPresent(learner -> {
						       appendLearnerStanding(out, course, learner, lessonId);
						       appendQuizStanding(out, course, learner);
						       appendLearnerNote(out, learner, lessonId);
					       });
					       return out.toString();
				       })
				       .orElse(null);
	}

	/** The lesson half of the {@code courseId:lessonId} pair, when present. */
	private UUID parseLessonId(String contextId) {
		if (contextId == null || !contextId.contains(":")) {
			return null;
		}
		try {
			return UUID.fromString(contextId.substring(contextId.indexOf(':') + 1).trim());
		} catch (IllegalArgumentException notAnId) {
			return null;
		}
	}

	private java.util.Optional<User> currentLearner() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			return java.util.Optional.empty();
		}
		return userRepository.findByEmail(authentication.getName());
	}

	private UUID parseCourseId(String contextId) {
		if (contextId == null || contextId.isBlank()) {
			return null;
		}

		// The lesson player identifies a position as "courseId:lessonId".
		String candidate = contextId.contains(":")
				                   ? contextId.substring(0, contextId.indexOf(':'))
				                   : contextId;

		try {
			return UUID.fromString(candidate.trim());
		} catch (IllegalArgumentException notAnId) {
			return null;
		}
	}

	private String render(Course course, UUID currentLessonId) {
		StringBuilder outline = new StringBuilder();
		outline.append("Course: ").append(course.getTitle());

		appendIfPresent(outline, "\nDescription: ", course.getDescription());
		appendIfPresent(outline, "\nCategory: ", course.getCategory());
		appendIfPresent(outline, "\nDifficulty: ", course.getDifficulty());

		if (course.getEstimatedDuration() != null) {
			outline.append("\nEstimated duration: ").append(course.getEstimatedDuration()).append(" minutes");
		}

		List<Module> modules = course.getModules();
		if (modules == null || modules.isEmpty()) {
			outline.append("\n\nThis course has no modules yet.");
			return outline.toString();
		}

		outline.append("\n\nIt has ").append(modules.size())
				.append(modules.size() == 1 ? " module:" : " modules:");

		int moduleNumber = 0;
		for (Module module : modules) {
			if (++moduleNumber > MAX_MODULES) {
				outline.append("\n  ... and ").append(modules.size() - MAX_MODULES).append(" more modules");
				break;
			}
			renderModule(outline, moduleNumber, module, currentLessonId);
		}

		return outline.toString();
	}

	private void renderModule(StringBuilder outline, int number, Module module, UUID currentLessonId) {
		outline.append("\n").append(number).append(". ").append(module.getTitle());
		appendIfPresent(outline, " -- ", module.getDescription());

		List<CourseLesson> lessons = module.getLessons();
		if (lessons != null && !lessons.isEmpty()) {
			int shown = 0;
			for (CourseLesson lesson : lessons) {
				if (++shown > MAX_LESSONS_PER_MODULE) {
					outline.append("\n   - ... and ").append(lessons.size() - MAX_LESSONS_PER_MODULE).append(" more lessons");
					break;
				}
				boolean isCurrent = currentLessonId != null && currentLessonId.equals(lesson.getId());

				outline.append("\n   - Lesson: ").append(lesson.getTitle());
				if (lesson.getDurationMinutes() != null) {
					outline.append(" (").append(lesson.getDurationMinutes()).append(" min)");
				}
				if (isCurrent) {
					outline.append("   <-- the learner is on this lesson right now");
				}

				appendIfPresent(outline, "\n     Summary: ", lesson.getSummary());

				// The lesson's own words. Without these the assistant was asked to
				// explain material it had only ever seen the title of, so it answered
				// from general knowledge or invented something plausible.
				String body = LessonTextExtractor.toPlainText(
					lesson.getContentHtml(),
					isCurrent ? CURRENT_LESSON_CHARS : NEIGHBOUR_LESSON_CHARS
				);
				if (body != null) {
					outline.append(isCurrent ? "\n     Full text of this lesson:\n     " : "\n     Extract: ");
					outline.append(isCurrent ? body.replace("\n", "\n     ") : body.replace("\n", " "));
				}
			}
		}

		List<Quiz> quizzes = module.getQuizzes();
		if (quizzes != null && !quizzes.isEmpty()) {
			for (Quiz quiz : quizzes) {
				outline.append("\n   - Quiz: ").append(quiz.getTitle());
				if (quiz.getPassingScore() != null) {
					outline.append(" (pass at ").append(quiz.getPassingScore()).append("%)");
				}
			}
		}

		boolean hasLessons = lessons != null && !lessons.isEmpty();
		boolean hasQuizzes = quizzes != null && !quizzes.isEmpty();
		if (!hasLessons && !hasQuizzes) {
			outline.append("\n   - (no lessons or quizzes in this module)");
		}
	}

	/**
	 * Where this learner has got to.
	 *
	 * <p>The assistant could not answer "how am I doing" or "what is left" at all,
	 * because it was told what the course contains and nothing about the person
	 * asking. Only ever the caller's own record.
	 */
	private void appendLearnerStanding(StringBuilder out, Course course, User learner, UUID currentLessonId) {
		List<UUID> units = completableUnitIds(course);
		if (units.isEmpty()) {
			return;
		}

		java.util.Set<UUID> done = lessonProgressRepository
				                           .findByLearnerIdAndCourseId(learner.getId(), course.getId())
				                           .stream()
				                           .map(LessonProgress::getLessonId)
				                           .collect(java.util.stream.Collectors.toSet());

		int finished = (int) units.stream().filter(done::contains).count();
		int percent = (int) Math.round((finished * 100.0) / units.size());

		out.append("\n\nThis learner's progress in this course: ")
				.append(finished).append(" of ").append(units.size())
				.append(" lessons finished (").append(percent).append("%).");

		if (currentLessonId != null) {
			out.append(done.contains(currentLessonId)
					           ? " They have already finished the lesson they are on."
					           : " They have not finished the lesson they are on.");
		}

		units.stream()
				.filter(id -> !done.contains(id))
				.findFirst()
				.ifPresent(next -> lessonTitle(course, next)
						                   .ifPresent(title -> out.append(" The next unfinished lesson is \"").append(title).append("\".")));

		courseAssignmentRepository.findByCourseIdAndLearnerId(course.getId(), learner.getId())
				.ifPresent(enrolment -> appendEnrolment(out, enrolment));
	}

	private void appendEnrolment(StringBuilder out, CourseAssignment enrolment) {
		if (enrolment.getStatus() != null) {
			out.append(" Their enrolment is ").append(enrolment.getStatus()).append(".");
		}
		if (enrolment.getDueDate() != null) {
			out.append(" It is due ").append(enrolment.getDueDate()).append(".");
		}
	}

	/**
	 * How the learner has done on the assessments.
	 *
	 * <p>"Why did I fail?" and "how many tries do I have left?" were unanswerable:
	 * the assistant knew a quiz existed and nothing about the attempts.
	 */
	private void appendQuizStanding(StringBuilder out, Course course, User learner) {
		if (course.getModules() == null || course.getModules().isEmpty()) {
			return;
		}

		int allowed = Math.max(1, platformSettingService.getInt(SettingKeys.DEFAULT_MAX_ATTEMPTS, 3));
		int defaultPass = platformSettingService.getInt(SettingKeys.DEFAULT_PASSING_SCORE, 80);

		StringBuilder quizzes = new StringBuilder();
		for (Module module : course.getModules()) {
			if (module.getQuestions() == null || module.getQuestions().isEmpty()) {
				continue;
			}

			List<QuizAttempt> attempts = quizAttemptRepository
					                             .findByLearnerIdAndCourseIdAndModuleIdOrderByAttemptNumberAsc(
							                             learner.getId(), course.getId(), module.getId().toString());

			int pass = module.getQuizzes() != null && !module.getQuizzes().isEmpty()
					           && module.getQuizzes().get(0).getPassingScore() != null
					           ? module.getQuizzes().get(0).getPassingScore()
					           : defaultPass;

			quizzes.append("\n- ").append(module.getTitle())
					.append(" (pass at ").append(pass).append("%): ");

			if (attempts.isEmpty()) {
				quizzes.append("not attempted, ").append(allowed).append(" attempts available.");
				continue;
			}

			boolean passed = attempts.stream().anyMatch(a -> Boolean.TRUE.equals(a.getPassed()));
			Integer last = attempts.get(attempts.size() - 1).getScore();

			if (passed) {
				quizzes.append("passed, best effort recorded.");
			} else {
				int remaining = Math.max(0, allowed - attempts.size());
				quizzes.append("not passed yet, last score ").append(last).append("%, ")
						.append(remaining).append(remaining == 1 ? " attempt left." : " attempts left.");
			}
		}

		if (quizzes.length() > 0) {
			out.append("\n\nTheir assessment record:").append(quizzes);
		}
	}

	/** Their own note on this lesson, so the assistant can build on what they wrote. */
	private void appendLearnerNote(StringBuilder out, User learner, UUID lessonId) {
		if (lessonId == null) {
			return;
		}

		learnerLessonStateRepository.findByLearnerIdAndLessonId(learner.getId(), lessonId)
				.map(LearnerLessonState::getNote)
				.filter(note -> note != null && !note.isBlank())
				.ifPresent(note -> out.append("\n\nThe note this learner wrote on this lesson:\n")
						                    .append(note.length() > 1500 ? note.substring(0, 1500) + "…" : note));
	}

	/** The units a learner ticks off: a module's lessons, or the module itself. */
	private List<UUID> completableUnitIds(Course course) {
		List<UUID> units = new java.util.ArrayList<>();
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

	private java.util.Optional<String> lessonTitle(Course course, UUID unitId) {
		if (course.getModules() == null) {
			return java.util.Optional.empty();
		}

		for (Module module : course.getModules()) {
			if (module.getId().equals(unitId)) {
				return java.util.Optional.ofNullable(module.getTitle());
			}
			if (module.getLessons() != null) {
				for (CourseLesson lesson : module.getLessons()) {
					if (lesson.getId().equals(unitId)) {
						return java.util.Optional.ofNullable(lesson.getTitle());
					}
				}
			}
		}
		return java.util.Optional.empty();
	}

	private void appendIfPresent(StringBuilder outline, String label, String value) {
		if (value != null && !value.isBlank()) {
			outline.append(label).append(value.trim());
		}
	}
}
