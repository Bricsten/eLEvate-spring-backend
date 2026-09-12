package com.scorm.elevate.service.adminConsoleService;

import com.scorm.elevate.dtos.adminConsole.CourseRosterEntryDto;
import com.scorm.elevate.dtos.adminConsole.LearnerOverviewDto;
import com.scorm.elevate.dtos.adminConsole.PendingSubmissionDto;
import com.scorm.elevate.entity.assignment.Assignment;
import com.scorm.elevate.entity.assignment.AssignmentSubmission;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.AssignmentSubmissionStatus;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.assignmentRepository.AssignmentRepository;
import com.scorm.elevate.repository.assignmentRepository.AssignmentSubmissionRepository;
import com.scorm.elevate.repository.certificateRepository.CertificateRepository;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The questions an administrator actually asks.
 *
 * <p>Each of these was answerable only by visiting several screens and filtering
 * each by hand, which in practice means they went unasked: whether anything is
 * waiting to be marked, and how one particular learner is getting on.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminConsoleService {

	private final AssignmentSubmissionRepository submissionRepository;
	private final AssignmentRepository assignmentRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final CourseRepository courseRepository;
	private final CertificateRepository certificateRepository;
	private final UserRepository userRepository;

	/**
	 * Everything handed in and not yet marked.
	 *
	 * <p>Submissions could be listed only one assignment at a time, so finding
	 * out whether anything was waiting meant opening every assignment in turn.
	 * Work sat unmarked because nobody knew it was there.
	 */
	@Transactional(readOnly = true)
	public List<PendingSubmissionDto> pendingSubmissions() {
		List<AssignmentSubmission> waiting =
				submissionRepository.findByStatusOrderBySubmittedAtDesc(AssignmentSubmissionStatus.SUBMITTED);

		if (waiting.isEmpty()) {
			return List.of();
		}

		Map<UUID, Assignment> assignments = new HashMap<>();
		assignmentRepository
				.findAllById(waiting.stream().map(AssignmentSubmission::getAssignmentId).distinct().toList())
				.forEach(assignment -> assignments.put(assignment.getId(), assignment));

		Map<UUID, User> learners = new HashMap<>();
		userRepository
				.findAllById(waiting.stream().map(AssignmentSubmission::getLearnerId).distinct().toList())
				.forEach(user -> learners.put(user.getId(), user));

		List<PendingSubmissionDto> pending = new ArrayList<>();
		for (AssignmentSubmission submission : waiting) {
			Assignment assignment = assignments.get(submission.getAssignmentId());
			User learner = learners.get(submission.getLearnerId());

			// Either being gone means the row describes nothing anybody can act on.
			if (assignment == null || learner == null) {
				continue;
			}

			pending.add(new PendingSubmissionDto(
					submission.getId(),
					assignment.getId(),
					assignment.getTitle(),
					assignment.getDueDate(),
					learner.getId(),
					displayName(learner),
					learner.getEmail(),
					submission.getSubmittedAt()
			));
		}

		return pending;
	}

	/**
	 * One learner's whole standing.
	 *
	 * <p>"How is this person getting on?" needed a course list, a progress
	 * screen, a certificates tab and an assignments screen, each filtered by
	 * hand.
	 */
	@Transactional(readOnly = true)
	public LearnerOverviewDto learnerOverview(UUID learnerId) {
		User learner = userRepository.findById(learnerId)
				               .orElseThrow(() -> new NotFoundException("Learner not found: " + learnerId));

		List<CourseAssignment> enrolments =
				courseAssignmentRepository.findByLearnerIdOrderByCreatedAtDesc(learnerId);

		Map<UUID, Course> courses = new HashMap<>();
		courseRepository
				.findAllById(enrolments.stream().map(CourseAssignment::getCourseId).distinct().toList())
				.forEach(course -> courses.put(course.getId(), course));

		List<LearnerOverviewDto.CourseStandingDto> standings = new ArrayList<>();
		for (CourseAssignment enrolment : enrolments) {
			Course course = courses.get(enrolment.getCourseId());
			if (course == null) {
				continue;
			}

			standings.add(new LearnerOverviewDto.CourseStandingDto(
					course.getId(),
					course.getTitle(),
					enrolment.getStatus() == null ? "ASSIGNED" : enrolment.getStatus().name(),
					enrolment.getProgress() == null ? 0 : enrolment.getProgress(),
					Boolean.TRUE.equals(enrolment.getAccessRevoked()),
					enrolment.getDueDate()
			));
		}

		return new LearnerOverviewDto(
				learner.getId(),
				displayName(learner),
				learner.getEmail(),
				learner.isAccountBlocked(),
				learner.getCreatedAt(),
				standings,
				certificateRepository.findAllByLearnerIdOrderByCreatedAtDesc(learnerId).size(),
				(int) submissionRepository.countByLearnerIdAndStatus(learnerId, AssignmentSubmissionStatus.ASSIGNED),
				learner.getLastLoginAt()
		);
	}

	/**
	 * Who is on a course, and how far each of them has got.
	 *
	 * <p>Nothing could answer this. Learners could be put onto a course and never
	 * listed from it, so "is anybody actually doing this?" and "who is behind?"
	 * had to be pieced together from the enrolment screen by hand.
	 *
	 * <p>Includes learners whose access has been withdrawn, marked as such: they
	 * are part of the history of the course, and leaving them out makes a roster
	 * that quietly disagrees with the enrolment count.
	 */
	@Transactional(readOnly = true)
	public List<CourseRosterEntryDto> courseRoster(UUID courseId) {
		List<CourseAssignment> enrolments =
				courseAssignmentRepository.findByCourseIdOrderByCreatedAtDesc(courseId);

		if (enrolments.isEmpty()) {
			return List.of();
		}

		Map<UUID, User> learners = new HashMap<>();
		userRepository
				.findAllById(enrolments.stream().map(CourseAssignment::getLearnerId).distinct().toList())
				.forEach(user -> learners.put(user.getId(), user));

		List<CourseRosterEntryDto> roster = new ArrayList<>();
		for (CourseAssignment enrolment : enrolments) {
			User learner = learners.get(enrolment.getLearnerId());
			if (learner == null) {
				continue;
			}

			roster.add(new CourseRosterEntryDto(
					learner.getId(),
					displayName(learner),
					learner.getEmail(),
					enrolment.getStatus() == null ? "ASSIGNED" : enrolment.getStatus().name(),
					enrolment.getProgress() == null ? 0 : enrolment.getProgress(),
					Boolean.TRUE.equals(enrolment.getAccessRevoked()),
					enrolment.getDueDate(),
					enrolment.getCreatedAt()
			));
		}

		return roster;
	}

	private String displayName(User user) {
		String first = user.getFirstName() == null ? "" : user.getFirstName();
		String last = user.getLastName() == null ? "" : user.getLastName();
		String name = (first + " " + last).trim();
		return name.isEmpty() ? user.getEmail() : name;
	}
}
