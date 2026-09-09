package com.scorm.elevate.service.chatService;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseLesson.CourseLesson;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.quiz.Quiz;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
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

	private final CourseRepository courseRepository;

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

		return courseRepository.findById(courseId)
				       .map(this::render)
				       .orElse(null);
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

	private String render(Course course) {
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
			renderModule(outline, moduleNumber, module);
		}

		return outline.toString();
	}

	private void renderModule(StringBuilder outline, int number, Module module) {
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
				outline.append("\n   - Lesson: ").append(lesson.getTitle());
				if (lesson.getDurationMinutes() != null) {
					outline.append(" (").append(lesson.getDurationMinutes()).append(" min)");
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

	private void appendIfPresent(StringBuilder outline, String label, String value) {
		if (value != null && !value.isBlank()) {
			outline.append(label).append(value.trim());
		}
	}
}
