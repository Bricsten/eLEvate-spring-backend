package com.scorm.elevate.service.certificateService;
import com.scorm.elevate.utils.displayNames.DisplayNames;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.entity.scormSession.ScormSession;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.enums.ScormSessionStatus;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormSessionRepository.ScormSessionRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
@Component
@Slf4j
@RequiredArgsConstructor
public class CertificateCompletionBackfillService {

	public record BackfillSummary(int nativeCourseCertificates, int scormCertificates) {}

	private final CourseAssignmentRepository courseAssignmentRepository;
	private final CourseRepository courseRepository;
	private final ScormSessionRepository scormSessionRepository;
	private final ScormContentRepository scormContentRepository;
	private final UserRepository userRepository;
	private final ProfileRepository profileRepository;
	private final CertificateService certificateService;

	@EventListener(ApplicationReadyEvent.class)
	public void onApplicationReady() {
		backfillMissingCertificates();
	}

	@Transactional
	public BackfillSummary backfillMissingCertificates() {
		int nativeCount = backfillCompletedAssignments();
		int scormCount = backfillCompletedScormSessions();
		return new BackfillSummary(nativeCount, scormCount);
	}

	@Transactional
	public int backfillCompletedAssignments() {
		List<CourseAssignment> completedAssignments = courseAssignmentRepository.findAll().stream()
				.filter(this::isCompletedAssignment)
				.toList();

		int issued = 0;
		for (CourseAssignment assignment : completedAssignments) {
			Course course = courseRepository.findById(assignment.getCourseId()).orElse(null);
			User learner = userRepository.findById(assignment.getLearnerId()).orElse(null);
			if (course == null || learner == null) {
				continue;
			}

			String recipientName = resolveRecipientName(learner);
			if (recipientName.isBlank()) {
				continue;
			}

			LocalDate issueDate = assignment.getCompletedAt() != null
					? assignment.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate()
					: LocalDate.now();
			Long completionDurationMinutes = course.getTimeRequirement() != null && course.getTimeRequirement() > 0
					? course.getTimeRequirement()
					: course.getEstimatedDuration();

			try {
				certificateService.issueCertificateForCompletion(
						recipientName,
						course.getTitle(),
						issueDate,
						completionDurationMinutes,
						learner.getId(),
						"COURSE_ASSIGNMENT",
						assignment.getId()
				);
				issued++;
			} catch (Exception error) {
				log.warn("Failed to backfill native course certificate for learner '{}' and course '{}': {}",
						recipientName, course.getTitle(), error.getMessage());
			}
		}

		if (issued > 0) {
			log.info("Backfilled {} native course certificate(s) from completed assignments", issued);
		}
		return issued;
	}

	@Transactional
	public int backfillCompletedScormSessions() {
		List<ScormSession> completedSessions = scormSessionRepository.findAll().stream()
				.filter(this::isCompletedScormSession)
				.toList();

		int issued = 0;
		for (ScormSession session : completedSessions) {
			var content = scormContentRepository.findById(session.getScormContentId()).orElse(null);
			User learner = userRepository.findById(session.getLearnerId()).orElse(null);
			if (content == null || learner == null) {
				continue;
			}

			String recipientName = resolveRecipientName(learner);
			if (recipientName.isBlank()) {
				continue;
			}

			LocalDate issueDate = session.getCompletedAt() != null
					? session.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate()
					: LocalDate.now();
			Long completionDurationMinutes = content.getEstimatedDuration();

			try {
				certificateService.issueCertificateForCompletion(
						recipientName,
						content.getTitle(),
						issueDate,
						completionDurationMinutes,
						learner.getId(),
						"SCORM_SESSION",
						session.getId()
				);
				issued++;
			} catch (Exception error) {
				log.warn("Failed to backfill SCORM certificate for learner '{}' and content '{}': {}",
						recipientName, content.getTitle(), error.getMessage());
			}
		}

		if (issued > 0) {
			log.info("Backfilled {} SCORM certificate(s) from completed sessions", issued);
		}
		return issued;
	}

	private boolean isCompletedAssignment(CourseAssignment assignment) {
		return assignment.getStatus() == CourseAssignmentStatus.COMPLETED
				|| (assignment.getProgress() != null && assignment.getProgress() >= 100);
	}

	private boolean isCompletedScormSession(ScormSession session) {
		return session.getStatus() == ScormSessionStatus.COMPLETED
				|| (session.getProgress() != null && session.getProgress() >= 100);
	}

	private String resolveRecipientName(User learner) {
		String email = learner.getEmail() == null ? "" : learner.getEmail().trim();
		if (!email.isBlank()) {
			String profileName = profileRepository.findByEmail(email)
					.map(Profile::getFullName)
					.map(String::trim)
					.orElse("");
			if (!profileName.isBlank()) {
				return profileName;
			}
		}

		return DisplayNames.joinOrEmailLocalPart(
				learner.getEmail(), learner.getFirstName(), learner.getLastName()
		);
	}
}
