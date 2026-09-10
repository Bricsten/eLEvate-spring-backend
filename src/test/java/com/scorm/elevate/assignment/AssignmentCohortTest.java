package com.scorm.elevate.assignment;

import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.dtos.assignment.CreateAssignmentRequestDto;
import com.scorm.elevate.entity.assignment.Assignment;
import com.scorm.elevate.entity.assignment.AssignmentSubmission;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.assignmentRepository.AssignmentRepository;
import com.scorm.elevate.repository.assignmentRepository.AssignmentSubmissionRepository;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.assignmentService.AssignmentService;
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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * An assignment placed in a course should reach the course's learners without
 * the author reselecting them, and must never be created with nobody to receive
 * it.
 */
class AssignmentCohortTest {

	private static final UUID COURSE_ID = UUID.randomUUID();

	private List<CourseAssignment> enrolments;
	private List<AssignmentSubmission> submissions;
	private AssignmentService service;

	private static CourseAssignment enrolment(UUID learnerId, boolean revoked) {
		CourseAssignment enrolment = new CourseAssignment();
		enrolment.setId(UUID.randomUUID());
		enrolment.setCourseId(COURSE_ID);
		enrolment.setLearnerId(learnerId);
		enrolment.setAccessRevoked(revoked);
		return enrolment;
	}

	@BeforeEach
	void setUp() {
		enrolments = new ArrayList<>();
		submissions = new ArrayList<>();

		CourseAssignmentRepository courseAssignments = mock(CourseAssignmentRepository.class);
		when(courseAssignments.findByCourseIdAndAccessRevokedFalse(COURSE_ID))
				.thenAnswer(invocation -> enrolments.stream()
						.filter(item -> !Boolean.TRUE.equals(item.getAccessRevoked()))
						.toList());

		AssignmentRepository assignments = mock(AssignmentRepository.class);
		when(assignments.save(any(Assignment.class))).thenAnswer(invocation -> {
			Assignment assignment = invocation.getArgument(0);
			if (assignment.getId() == null) assignment.setId(UUID.randomUUID());
			return assignment;
		});

		AssignmentSubmissionRepository submissionRepository = mock(AssignmentSubmissionRepository.class);
		when(submissionRepository.save(any(AssignmentSubmission.class))).thenAnswer(invocation -> {
			AssignmentSubmission submission = invocation.getArgument(0);
			submissions.add(submission);
			return submission;
		});
		when(submissionRepository.findByAssignmentIdOrderByCreatedAtAsc(any()))
				.thenAnswer(invocation -> List.copyOf(submissions));

		User author = new User();
		author.setId(UUID.randomUUID());
		author.setEmail("teacher@example.com");
		UserRepository users = mock(UserRepository.class);
		when(users.findByEmail("teacher@example.com")).thenReturn(Optional.of(author));
		when(users.existsById(any())).thenReturn(true);

		// A real cache rather than a mock: it is pure in-memory logic, and stubbing
		// it would only assert that the test knows how it is called.
		service = new AssignmentService(
				courseAssignments, assignments, submissionRepository, users,
				mock(com.scorm.elevate.service.notificationService.NotificationService.class),
				mock(MinioConfig.class),
				new com.scorm.elevate.service.presignedUrlCache.PresignedUrlCache()
		);

		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken("teacher@example.com", null, List.of())
		);
	}

	@AfterEach
	void tearDown() {
		SecurityContextHolder.clearContext();
	}

	private CreateAssignmentRequestDto request(UUID courseId, List<UUID> learnerIds) {
		return new CreateAssignmentRequestDto(
				"Reflection task", "Write 300 words", null, courseId, null, List.of(), learnerIds
		);
	}

	@Test
	void assignsToEveryLearnerEnrolledOnTheCourse() {
		enrolments.add(enrolment(UUID.randomUUID(), false));
		enrolments.add(enrolment(UUID.randomUUID(), false));
		enrolments.add(enrolment(UUID.randomUUID(), false));

		service.createAssignment(request(COURSE_ID, null));

		assertThat(submissions).hasSize(3);
	}

	@Test
	void excludesLearnersWhoseCourseAccessWasRevoked() {
		enrolments.add(enrolment(UUID.randomUUID(), false));
		enrolments.add(enrolment(UUID.randomUUID(), true));

		service.createAssignment(request(COURSE_ID, List.of()));

		// Revoked learners should not receive new work.
		assertThat(submissions).hasSize(1);
	}

	@Test
	void explicitRecipientsTakePrecedenceSoASubsetCanBeTargeted() {
		enrolments.add(enrolment(UUID.randomUUID(), false));
		enrolments.add(enrolment(UUID.randomUUID(), false));
		UUID chosen = UUID.randomUUID();

		service.createAssignment(request(COURSE_ID, List.of(chosen)));

		assertThat(submissions).hasSize(1);
		assertThat(submissions.get(0).getLearnerId()).isEqualTo(chosen);
	}

	@Test
	void deduplicatesRepeatedRecipients() {
		UUID learner = UUID.randomUUID();

		service.createAssignment(request(null, List.of(learner, learner, learner)));

		assertThat(submissions).hasSize(1);
	}

	@Test
	void refusesWhenThereIsNeitherACourseNorAnyLearners() {
		assertThatThrownBy(() -> service.createAssignment(request(null, List.of())))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("choose a course");
	}

	@Test
	void refusesACourseThatNobodyIsEnrolledOn() {
		// Creating an assignment nobody receives is a silent failure.
		assertThatThrownBy(() -> service.createAssignment(request(COURSE_ID, null)))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("No learners are enrolled");
	}

	@Test
	void reportsTheCohortSizeForTheAuthoringForm() {
		enrolments.add(enrolment(UUID.randomUUID(), false));
		enrolments.add(enrolment(UUID.randomUUID(), false));
		enrolments.add(enrolment(UUID.randomUUID(), true));

		assertThat(service.countCourseCohort(COURSE_ID)).isEqualTo(2);
	}
}
