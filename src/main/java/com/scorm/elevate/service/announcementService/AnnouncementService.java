package com.scorm.elevate.service.announcementService;

import com.scorm.elevate.dtos.announcement.AnnouncementDto;
import com.scorm.elevate.dtos.announcement.SendAnnouncementRequestDto;
import com.scorm.elevate.entity.announcement.Announcement;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.NotificationType;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.announcementRepository.AnnouncementRepository;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.notificationService.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Letting a person say something to learners.
 *
 * <p>Every notification this platform sent was the software reacting: work
 * assigned, a deadline approaching, a mark recorded. Nobody could simply say a
 * thing — that a deadline had moved, that a video was being replaced, that the
 * office was shut on Friday. An administrator with something to tell two
 * hundred learners had to leave the platform and write the email themselves.
 *
 * <p>Sent through the same channel as everything else, so it lands in the bell
 * and, for learners who have not turned that off, in their inbox. A separate
 * mechanism would mean a second set of preferences to respect and a second way
 * to get it wrong.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AnnouncementService {

	/** Enough history to answer "what have we been telling people?". */
	private static final int MAX_LISTED = 50;

	private final AnnouncementRepository announcementRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final CourseRepository courseRepository;
	private final UserRepository userRepository;
	private final NotificationService notificationService;

	/**
	 * Says something to every learner, or to the learners on one course.
	 *
	 * <p>Learners whose access has been withdrawn are left out of a course
	 * announcement: they cannot open the thing being discussed, so telling them
	 * about it is noise at best and confusing at worst.
	 */
	@Transactional
	public AnnouncementDto send(SendAnnouncementRequestDto request) {
		User sender = currentUser();

		Course course = null;
		List<UUID> recipients;

		if (request.courseId() == null) {
			recipients = userRepository.findAllByRole(UserRole.STUDENT)
					             .stream()
					             .filter(user -> !user.isAccountBlocked())
					             .map(User::getId)
					             .toList();
		} else {
			course = courseRepository.findById(request.courseId())
					         .orElseThrow(() -> new NotFoundException("Course not found: " + request.courseId()));

			recipients = courseAssignmentRepository.findByCourseIdAndAccessRevokedFalse(course.getId())
					             .stream()
					             .map(CourseAssignment::getLearnerId)
					             .filter(java.util.Objects::nonNull)
					             .distinct()
					             .toList();
		}

		if (recipients.isEmpty()) {
			throw new BadRequestException(
					request.courseId() == null
							? "There are no learners to send this to."
							: "Nobody is enrolled on that course, so there is nobody to tell."
			);
		}

		Announcement saved = announcementRepository.save(Announcement.builder()
				.title(request.title().trim())
				.body(request.body().trim())
				.courseId(request.courseId())
				.sentById(sender.getId())
				.sentByEmail(sender.getEmail())
				.recipientCount(recipients.size())
				.build());

		notificationService.notifyAll(
				recipients,
				NotificationType.ANNOUNCEMENT,
				saved.getTitle(),
				saved.getBody(),
				course == null ? "/learner" : "/course/" + course.getId()
		);

		log.info("Announcement '{}' sent to {} learner(s) by {}",
				saved.getTitle(), recipients.size(), sender.getEmail());

		return toDto(saved, course == null ? null : course.getTitle());
	}

	/** What has been said lately, newest first. */
	@Transactional(readOnly = true)
	public List<AnnouncementDto> recent() {
		List<Announcement> announcements =
				announcementRepository.findAllByOrderByCreatedAtDesc(Limit.of(MAX_LISTED));

		Map<UUID, String> courseTitles = courseRepository
				                                 .findAllById(announcements.stream()
						                                              .map(Announcement::getCourseId)
						                                              .filter(java.util.Objects::nonNull)
						                                              .distinct()
						                                              .toList())
				                                 .stream()
				                                 .collect(Collectors.toMap(Course::getId, Course::getTitle, (a, b) -> a));

		return announcements.stream()
				       .map(announcement -> toDto(
						       announcement,
						       announcement.getCourseId() == null
								       ? null
								       : courseTitles.get(announcement.getCourseId())
				       ))
				       .toList();
	}

	private AnnouncementDto toDto(Announcement announcement, String courseTitle) {
		return new AnnouncementDto(
				announcement.getId(),
				announcement.getTitle(),
				announcement.getBody(),
				announcement.getCourseId(),
				courseTitle,
				announcement.getSentByEmail(),
				announcement.getRecipientCount() == null ? 0 : announcement.getRecipientCount(),
				announcement.getCreatedAt()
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
}
