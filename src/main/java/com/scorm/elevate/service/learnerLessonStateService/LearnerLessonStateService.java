package com.scorm.elevate.service.learnerLessonStateService;

import com.scorm.elevate.dtos.learnerLessonState.LearnerLessonStateDto;
import com.scorm.elevate.dtos.learnerLessonState.ResumePointDto;
import com.scorm.elevate.dtos.learnerLessonState.UpdateLearnerLessonStateRequest;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseLesson.CourseLesson;
import com.scorm.elevate.entity.learnerLessonState.LearnerLessonState;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.learnerLessonStateRepository.LearnerLessonStateRepository;
import com.scorm.elevate.repository.lessonProgressRepository.LessonProgressRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.entity.lessonProgress.LessonProgress;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Notes, bookmarks and the place a learner stopped.
 *
 * <p>None of this was kept. Leaving a course mid-lesson lost the position in the
 * video and any note being written, and reopening the course landed at the top
 * with no indication of where the learner had been -- so continuing a course
 * meant remembering where you were and scrolling to find it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LearnerLessonStateService {

	private final LearnerLessonStateRepository stateRepository;
	private final LessonProgressRepository lessonProgressRepository;
	private final CourseRepository courseRepository;
	private final UserRepository userRepository;

	/** Everything this learner has in this course, keyed by lesson. */
	@Transactional(readOnly = true)
	public List<LearnerLessonStateDto> listForCourse(UUID courseId) {
		User learner = currentUser();
		return stateRepository.findByLearnerIdAndCourseId(learner.getId(), courseId)
				       .stream()
				       .map(this::toDto)
				       .toList();
	}

	/**
	 * Records what changed in one lesson.
	 *
	 * <p>A partial update: the player saves a video position every few seconds
	 * while a note may be half-typed, so a null field means "leave this alone"
	 * rather than "clear it". Without that, a position save would wipe the note
	 * the learner was in the middle of writing.
	 */
	@Transactional
	public LearnerLessonStateDto update(UUID courseId, UUID lessonId, UpdateLearnerLessonStateRequest request) {
		User learner = currentUser();
		Course course = courseRepository.findById(courseId)
				                .orElseThrow(() -> new NotFoundException("Course not found with id: " + courseId));

		if (!lessonIdsIn(course).contains(lessonId)) {
			throw new BadRequestException("That lesson is not part of this course.");
		}

		LearnerLessonState state = stateRepository
				                           .findByLearnerIdAndLessonId(learner.getId(), lessonId)
				                           .orElseGet(() -> LearnerLessonState.builder()
						                                            .learnerId(learner.getId())
						                                            .courseId(courseId)
						                                            .lessonId(lessonId)
						                                            .build());

		if (request.note() != null) {
			state.setNote(request.note());
		}
		if (request.bookmarked() != null) {
			state.setBookmarked(request.bookmarked());
		}
		if (request.lastPositionSeconds() != null) {
			// Only ever forward. A player that reports 0 while seeking, or a stale
			// save arriving late, must not throw away a learner's real position.
			state.setLastPositionSeconds(Math.max(
					state.getLastPositionSeconds() == null ? 0 : state.getLastPositionSeconds(),
					request.lastPositionSeconds()
			));
		}
		if (request.lastPage() != null) {
			// Unlike a video position this is set directly: a reader legitimately
			// turns back to re-read, and the page they are on is the page to return
			// them to, not the furthest they ever reached.
			state.setLastPage(request.lastPage());
		}
		state.setLastSeenAt(Instant.now());

		try {
			return toDto(stateRepository.save(state));
		} catch (DataIntegrityViolationException raced) {
			// Two saves for the same lesson arrived together; the unique constraint
			// settled it, so re-read rather than failing the learner's save.
			log.debug("Lesson state for {} raced; re-reading", lessonId);
			return stateRepository.findByLearnerIdAndLessonId(learner.getId(), lessonId)
					       .map(this::toDto)
					       .orElseThrow(() -> raced);
		}
	}

	/**
	 * Where to put the learner when they open this course again.
	 *
	 * <p>The most recently seen lesson, unless it is already finished -- in which
	 * case the next unfinished one, because sending someone back to a lesson they
	 * completed is the same dead end as sending them to the top.
	 */
	@Transactional(readOnly = true)
	public Optional<ResumePointDto> resumePoint(UUID courseId) {
		User learner = currentUser();
		Course course = courseRepository.findById(courseId)
				                .orElseThrow(() -> new NotFoundException("Course not found with id: " + courseId));

		Map<UUID, LessonLabel> labels = labelsFor(course);
		if (labels.isEmpty()) {
			return Optional.empty();
		}

		Set<UUID> completed = lessonProgressRepository
				                      .findByLearnerIdAndCourseId(learner.getId(), courseId)
				                      .stream()
				                      .map(LessonProgress::getLessonId)
				                      .collect(Collectors.toSet());

		Optional<LearnerLessonState> lastSeen = stateRepository
				                                        .findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(learner.getId(), courseId);

		UUID target = lastSeen
				              .map(LearnerLessonState::getLessonId)
				              .filter(labels::containsKey)
				              .filter(id -> !completed.contains(id))
				              .orElseGet(() -> labels.keySet().stream()
						                               .filter(id -> !completed.contains(id))
						                               .findFirst()
						                               .orElse(null));

		if (target == null) {
			return Optional.empty();
		}

		LessonLabel label = labels.get(target);
		int position = lastSeen
				               .filter(state -> state.getLessonId().equals(target))
				               .map(LearnerLessonState::getLastPositionSeconds)
				               .orElse(0);

		return Optional.of(new ResumePointDto(
				target, label.lessonTitle(), label.moduleTitle(), position, completed.contains(target)
		));
	}

	/** The lessons of a course in order, with the module each belongs to. */
	private Map<UUID, LessonLabel> labelsFor(Course course) {
		Map<UUID, LessonLabel> labels = new LinkedHashMap<>();
		if (course.getModules() == null) {
			return labels;
		}

		for (Module module : course.getModules()) {
			List<CourseLesson> lessons = module.getLessons();
			if (lessons != null && !lessons.isEmpty()) {
				for (CourseLesson lesson : lessons) {
					labels.put(lesson.getId(), new LessonLabel(lesson.getTitle(), module.getTitle()));
				}
			} else {
				// Courses authored before lessons existed: the module is the unit.
				labels.put(module.getId(), new LessonLabel(module.getTitle(), module.getTitle()));
			}
		}
		return labels;
	}

	private Set<UUID> lessonIdsIn(Course course) {
		return labelsFor(course).keySet();
	}

	private LearnerLessonStateDto toDto(LearnerLessonState state) {
		return new LearnerLessonStateDto(
				state.getLessonId(),
				state.getNote(),
				Boolean.TRUE.equals(state.getBookmarked()),
				state.getLastPositionSeconds() == null ? 0 : state.getLastPositionSeconds(),
				state.getLastPage() == null ? 0 : state.getLastPage(),
				state.getLastSeenAt()
		);
	}

	private User currentUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new NotFoundException("No authenticated user.");
		}
		return userRepository.findByEmail(authentication.getName())
				       .orElseThrow(() -> new NotFoundException("Authenticated user not found."));
	}

	private record LessonLabel(String lessonTitle, String moduleTitle) {}
}
