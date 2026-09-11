package com.scorm.elevate.service.notificationService;

import com.scorm.elevate.entity.assignment.Assignment;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.scormAssignment.ScormAssignment;
import com.scorm.elevate.enums.AssignmentSubmissionStatus;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.enums.NotificationType;
import com.scorm.elevate.repository.assignmentRepository.AssignmentRepository;
import com.scorm.elevate.repository.assignmentRepository.AssignmentSubmissionRepository;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.scormAssignmentRepository.ScormAssignmentRepository;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Reminds a learner that something is due, and tells them when it is late.
 *
 * <p>A due date was said once, in the notification that announced the work, at a
 * moment the learner may not have been looking. After that the platform never
 * mentioned it again: work went overdue in silence and the first anyone heard
 * was an administrator asking why it had not been done.
 *
 * <p>Two reminders, not a stream: three days before, and once on the day it
 * becomes late. Anything more often is noise that gets muted, and a muted
 * reminder is worth less than none.
 *
 * <p>Every send is keyed, so this can run as often as it likes, can run on
 * several instances at once, and can be re-run after a failure without saying
 * anything twice -- a unique index refuses the duplicate rather than a query
 * this job has to remember to make.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DueDateReminderWorker {

	/** How far ahead to warn. Long enough to act on, short enough to still be true. */
	private static final int NOTICE_DAYS = 3;

	private final CourseAssignmentRepository courseAssignmentRepository;
	private final ScormAssignmentRepository scormAssignmentRepository;
	private final AssignmentRepository assignmentRepository;
	private final AssignmentSubmissionRepository assignmentSubmissionRepository;
	private final CourseRepository courseRepository;
	private final ScormContentRepository scormContentRepository;
	private final NotificationService notificationService;

	/**
	 * Hourly rather than daily so a platform that was down at the wrong moment
	 * still sends the day's reminders, and a due date set this morning for
	 * tomorrow is not missed until tomorrow.
	 */
	@Scheduled(
			initialDelayString = "${app.reminders.initial-delay-ms:120000}",
			fixedDelayString = "${app.reminders.interval-ms:3600000}"
	)
	public void sendDueReminders() {
		LocalDate today = LocalDate.now();
		int sent = 0;

		try {
			sent += remindCourses(today);
			sent += remindPackages(today);
			sent += remindAssignments(today);
		} catch (RuntimeException failure) {
			// A reminder run that fails must not take the scheduler down with it:
			// Spring stops a fixed-delay task permanently once it throws.
			log.error("Due-date reminder run failed: {}", failure.getMessage(), failure);
			return;
		}

		if (sent > 0) {
			log.info("Sent {} due-date reminder(s)", sent);
		}
	}

	private int remindCourses(LocalDate today) {
		LocalDate horizon = today.plusDays(NOTICE_DAYS);

		// From yesterday, so something that fell due overnight is still caught.
		List<CourseAssignment> due = courseAssignmentRepository
				.findByAccessRevokedFalseAndStatusNotAndDueDateBetween(
						CourseAssignmentStatus.COMPLETED, today.minusDays(1), horizon);

		if (due.isEmpty()) {
			return 0;
		}

		Map<UUID, String> titles = courseRepository
				.findAllById(due.stream().map(CourseAssignment::getCourseId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(course -> course.getId(), course -> course.getTitle(), (a, b) -> a));

		int sent = 0;
		for (CourseAssignment assignment : due) {
			String title = titles.get(assignment.getCourseId());
			if (title == null) {
				continue;
			}

			sent += send(
					assignment.getLearnerId(),
					title,
					assignment.getDueDate(),
					today,
					"/course/" + assignment.getCourseId(),
					"course:" + assignment.getId()
			) ? 1 : 0;
		}
		return sent;
	}

	private int remindPackages(LocalDate today) {
		List<ScormAssignment> due = scormAssignmentRepository
				.findByAccessRevokedFalseAndStatusNotAndDueDateBetween(
						CourseAssignmentStatus.COMPLETED, today.minusDays(1), today.plusDays(NOTICE_DAYS));

		if (due.isEmpty()) {
			return 0;
		}

		Map<UUID, String> titles = scormContentRepository
				.findAllById(due.stream().map(ScormAssignment::getScormContentId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(content -> content.getId(), content -> content.getTitle(), (a, b) -> a));

		int sent = 0;
		for (ScormAssignment assignment : due) {
			String title = titles.get(assignment.getScormContentId());
			if (title == null) {
				continue;
			}

			sent += send(
					assignment.getLearnerId(),
					title,
					assignment.getDueDate(),
					today,
					"/player/" + assignment.getScormContentId(),
					"package:" + assignment.getId()
			) ? 1 : 0;
		}
		return sent;
	}

	private int remindAssignments(LocalDate today) {
		List<Assignment> due = assignmentRepository
				.findByDueDateBetween(today.minusDays(1), today.plusDays(NOTICE_DAYS));

		if (due.isEmpty()) {
			return 0;
		}

		Map<UUID, Assignment> byId = due.stream()
				.collect(Collectors.toMap(Assignment::getId, Function.identity(), (a, b) -> a));

		// Only what has not been handed in: a learner who submitted early should
		// not be chased, and a marked submission is finished business.
		List<com.scorm.elevate.entity.assignment.AssignmentSubmission> outstanding =
				assignmentSubmissionRepository.findByAssignmentIdInAndStatus(
						byId.keySet(), AssignmentSubmissionStatus.ASSIGNED);

		int sent = 0;
		for (com.scorm.elevate.entity.assignment.AssignmentSubmission submission : outstanding) {
			Assignment assignment = byId.get(submission.getAssignmentId());
			if (assignment == null) {
				continue;
			}

			sent += send(
					submission.getLearnerId(),
					assignment.getTitle(),
					assignment.getDueDate(),
					today,
					"/learner?section=assignments",
					"assignment:" + submission.getId()
			) ? 1 : 0;
		}
		return sent;
	}

	/**
	 * One reminder, at most once per item per window.
	 *
	 * <p>The window is part of the key, so the three-days-out warning and the
	 * late notice are two different things to say about the same item rather
	 * than one thing said twice.
	 */
	private boolean send(
			UUID learnerId,
			String title,
			LocalDate dueDate,
			LocalDate today,
			String link,
			String subject
	) {
		if (learnerId == null || dueDate == null) {
			return false;
		}

		boolean late = dueDate.isBefore(today);

		return notificationService.notifyOnce(
				learnerId,
				late ? NotificationType.OVERDUE : NotificationType.DUE_SOON,
				late ? "Overdue: " + title : "Due soon: " + title,
				late
						? "This was due " + dueDate + " and is not finished yet."
						: dueDate.isEqual(today)
								? "This is due today."
								: "This is due " + dueDate + ".",
				link,
				subject + ":" + (late ? "overdue" : "due") + ":" + dueDate
		);
	}
}
