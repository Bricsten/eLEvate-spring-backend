package com.scorm.elevate.service.scormSessionService;
import com.scorm.elevate.utils.displayNames.DisplayNames;

import com.scorm.elevate.dtos.scormSession.CreateScormSessionRequestDto;
import com.scorm.elevate.dtos.scormSession.ScormContentSessionSummaryDto;
import com.scorm.elevate.dtos.scormSession.ScormSessionResponseDto;
import com.scorm.elevate.dtos.scormSession.ScormSessionSummaryItemDto;
import com.scorm.elevate.dtos.scormSession.UpdateScormSessionProgressRequestDto;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.entity.scormEnrollment.ScormEnrollment;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.scormProgress.ScormProgress;
import com.scorm.elevate.entity.scormSession.ScormSession;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.ScormSessionStatus;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormEnrollmentRepository.ScormEnrollmentRepository;
import com.scorm.elevate.repository.scormProgressRepository.ScormProgressRepository;
import com.scorm.elevate.repository.scormSessionRepository.ScormSessionRepository;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.certificateService.CertificateService;
import com.scorm.elevate.service.scormAssignmentService.ScormAssignmentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ScormSessionService {

	private final ScormSessionRepository scormSessionRepository;
	private final ScormContentRepository scormContentRepository;
	private final ScormEnrollmentRepository scormEnrollmentRepository;
	private final ScormProgressRepository scormProgressRepository;
	private final UserRepository userRepository;
	private final ProfileRepository profileRepository;
	private final CertificateService certificateService;
	private final ScormAssignmentService scormAssignmentService;

	@Transactional
	public ScormSessionResponseDto createOrResumeSession(CreateScormSessionRequestDto requestDto) {
		// Launching had no access check of any kind, and the learner was whoever the
		// request said it was. A signed-in learner could open any package by pasting
		// its id -- private ones included -- and could record progress against
		// somebody else's account by sending their learnerId.
		User learner = scormAssignmentService.assertCurrentUserCanLaunch(requestDto.scormContentId());
		UUID learnerId = resolveLearner(learner, requestDto.learnerId());

		ScormContent content = findContentOrThrow(requestDto.scormContentId());
		ScormSession existing = scormSessionRepository
				.findTopByScormContentIdAndLearnerIdOrderByStartedAtDesc(requestDto.scormContentId(), learnerId)
				.orElse(null);

		if (existing != null && existing.getStatus() == ScormSessionStatus.ACTIVE) {
			existing.setLastAccessedAt(Instant.now());
			ScormSession saved = scormSessionRepository.save(existing);
			upsertEnrollment(requestDto.scormContentId(), learnerId, saved, false);
			log.info("Resumed active SCORM session {}", saved.getId());
			return toDto(saved, content);
		}

		int attemptNumber = (int) scormSessionRepository.countByScormContentIdAndLearnerId(requestDto.scormContentId(), learnerId) + 1;
		ScormSession session = ScormSession.builder()
				.scormContentId(content.getId())
				.learnerId(learnerId)
				.mode(requestDto.mode() != null && !requestDto.mode().isBlank() ? requestDto.mode() : "launch")
				.status(ScormSessionStatus.ACTIVE)
				.progress(0)
				.score(null)
				.location("")
				.suspendData("")
				.successStatus("unknown")
				.completionStatus("incomplete")
				.durationSeconds(0L)
				.attemptNumber(attemptNumber)
				.startedAt(Instant.now())
				.lastAccessedAt(Instant.now())
				.completedAt(null)
				.build();

		ScormSession saved = scormSessionRepository.save(session);
		upsertEnrollment(requestDto.scormContentId(), learnerId, saved, true);
		log.info("Created SCORM session {} for content {}", saved.getId(), content.getId());
		return toDto(saved, content);
	}

	@Transactional(readOnly = true)
	public ScormSessionResponseDto getSession(UUID id) {
		ScormSession session = scormSessionRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("SCORM session not found with id: " + id));
		return toDto(session, findContentOrThrow(session.getScormContentId()));
	}

	@Transactional
	public ScormSessionResponseDto updateProgress(UUID id, UpdateScormSessionProgressRequestDto requestDto) {
		ScormSession session = scormSessionRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("SCORM session not found with id: " + id));

		if (requestDto.progress() != null) {
			session.setProgress(Math.max(0, Math.min(100, requestDto.progress())));
		}
		if (requestDto.completionStatus() != null) {
			session.setCompletionStatus(requestDto.completionStatus());
		}
		if (requestDto.successStatus() != null) {
			session.setSuccessStatus(requestDto.successStatus());
		}
		if (requestDto.score() != null) {
			session.setScore(Math.max(0, Math.min(100, requestDto.score())));
		}
		if (requestDto.location() != null) {
			session.setLocation(requestDto.location());
		}
		if (requestDto.suspendData() != null) {
			session.setSuspendData(requestDto.suspendData());
		}
		if (requestDto.durationSeconds() != null) {
			session.setDurationSeconds(Math.max(0L, requestDto.durationSeconds()));
		}

		session.setLastAccessedAt(Instant.now());
		if ("completed".equalsIgnoreCase(session.getCompletionStatus())
				|| "passed".equalsIgnoreCase(session.getCompletionStatus())
				|| "failed".equalsIgnoreCase(session.getCompletionStatus())) {
			session.setStatus(ScormSessionStatus.COMPLETED);
			session.setCompletedAt(Instant.now());
		}

		ScormSession saved = scormSessionRepository.save(session);
		persistProgressSnapshot(saved);
		syncEnrollmentAfterSessionUpdate(saved);
		issueCertificateIfCompleted(saved, findContentOrThrow(saved.getScormContentId()));
		return toDto(saved, findContentOrThrow(saved.getScormContentId()));
	}

	@Transactional
	public ScormSessionResponseDto finishSession(UUID id) {
		ScormSession session = scormSessionRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("SCORM session not found with id: " + id));

		session.setStatus(ScormSessionStatus.TERMINATED);
		session.setLastAccessedAt(Instant.now());
		session.setCompletedAt(Instant.now());
		ScormSession saved = scormSessionRepository.save(session);
		persistProgressSnapshot(saved);
		syncEnrollmentAfterSessionUpdate(saved);
		return toDto(saved, findContentOrThrow(saved.getScormContentId()));
	}

	@Transactional(readOnly = true)
	/**
	 * Summaries for several packages in one call.
	 *
	 * <p>The package list previously issued one request per row -- up to sixty on
	 * a single page load -- which made the library slow to settle and hammered the
	 * API for data that is always fetched together.
	 *
	 * <p>A package that cannot be summarised is skipped rather than failing the
	 * batch, matching the per-row behaviour it replaces.
	 */
	public List<ScormContentSessionSummaryDto> getPackageSessionSummaries(List<UUID> scormContentIds, int limit) {
		if (scormContentIds == null || scormContentIds.isEmpty()) {
			return List.of();
		}

		// Bounded so a caller cannot ask for the whole library in one request.
		List<UUID> requested = scormContentIds.stream().filter(java.util.Objects::nonNull).distinct().limit(100).toList();

		List<ScormContentSessionSummaryDto> summaries = new java.util.ArrayList<>();
		for (UUID id : requested) {
			try {
				summaries.add(getPackageSessionSummary(id, limit));
			} catch (RuntimeException e) {
				log.debug("Skipping summary for {}: {}", id, e.getMessage());
			}
		}
		return summaries;
	}

	public ScormContentSessionSummaryDto getPackageSessionSummary(UUID scormContentId, int limit) {
		ScormContent content = findContentOrThrow(scormContentId);
		List<ScormSession> sessions = scormSessionRepository.findByScormContentIdOrderByLastAccessedAtDesc(scormContentId);
		List<ScormSession> recentSessions = sessions.stream()
				.limit(Math.max(1, limit))
				.toList();

		long totalLaunches = sessions.size();
		long activeSessions = sessions.stream().filter(session -> session.getStatus() == ScormSessionStatus.ACTIVE).count();
		long completedSessions = sessions.stream().filter(session -> session.getStatus() == ScormSessionStatus.COMPLETED).count();
		long terminatedSessions = sessions.stream().filter(session -> session.getStatus() == ScormSessionStatus.TERMINATED).count();
		long failedSessions = sessions.stream().filter(session -> session.getStatus() == ScormSessionStatus.FAILED).count();

		Set<UUID> uniqueLearnerIds = sessions.stream()
				.map(ScormSession::getLearnerId)
				.collect(Collectors.toCollection(LinkedHashSet::new));

		double averageScore = sessions.stream()
				.filter(session -> session.getScore() != null)
				.mapToInt(ScormSession::getScore)
				.average()
				.orElse(0.0d);

		double averageProgress = sessions.stream()
				.mapToInt(session -> session.getProgress() == null ? 0 : session.getProgress())
				.average()
				.orElse(0.0d);

		List<ScormSessionSummaryItemDto> recentSessionDtos = recentSessions.stream()
				.map(session -> new ScormSessionSummaryItemDto(
						session.getId(),
						session.getLearnerId(),
						session.getMode(),
						session.getStatus(),
						session.getProgress(),
						session.getScore(),
						session.getCompletionStatus(),
						session.getSuccessStatus(),
						session.getDurationSeconds(),
						session.getAttemptNumber(),
						session.getStartedAt(),
						session.getLastAccessedAt(),
						session.getCompletedAt()
				))
				.toList();

		return new ScormContentSessionSummaryDto(
				content.getId(),
				content.getTitle(),
				totalLaunches,
				activeSessions,
				completedSessions,
				terminatedSessions,
				failedSessions,
				uniqueLearnerIds.size(),
				Math.round(averageScore * 100.0d) / 100.0d,
				Math.round(averageProgress * 100.0d) / 100.0d,
				recentSessionDtos
		);
	}

	private ScormContent findContentOrThrow(UUID id) {
		return scormContentRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("SCORM package not found with id: " + id));
	}

	private ScormSessionResponseDto toDto(ScormSession session, ScormContent content) {
		return new ScormSessionResponseDto(
					session.getId(),
					session.getScormContentId(),
				session.getLearnerId(),
				session.getMode(),
				session.getStatus(),
				session.getProgress(),
				session.getScore(),
				session.getLocation(),
				session.getSuspendData(),
				session.getSuccessStatus(),
				session.getCompletionStatus(),
				session.getDurationSeconds(),
					session.getAttemptNumber(),
					content.getTitle(),
				content.getPackageVersion(),
				content.getScormVersion() != null ? content.getScormVersion().name() : null,
				content.getManifestIdentifier(),
				content.getLaunchFile(),
				content.getResourceCount(),
					buildLaunchUrl(content),
					session.getStartedAt(),
					session.getLastAccessedAt(),
					session.getCompletedAt(),
				session.getCreatedAt(),
				session.getUpdatedAt()
		);
	}

	private String buildLaunchUrl(ScormContent content) {
		if (content.getUploadPackages() != null && isZipPackage(content.getUploadPackages())) {
			String launchFile = content.getLaunchFile();
			if (launchFile != null && !launchFile.isBlank()) {
				return "/api/v1/scorm-content/" + content.getId() + "/assets/" + encodeLaunchPath(launchFile);
			}
		}

		return "/api/v1/scorm-content/" + content.getId() + "/launch";
	}

	private boolean isZipPackage(String uploadPackages) {
		String lower = uploadPackages.toLowerCase();
		return lower.contains(".zip") || lower.contains("format=zip") || lower.contains("/zip/");
	}

	private String encodeLaunchPath(String path) {
		if (path == null || path.isBlank()) {
			return "";
		}

		return java.util.Arrays.stream(path.replace("\\", "/").replaceFirst("^/+", "").split("/"))
				.filter(segment -> !segment.isBlank())
				.map(segment -> java.net.URLEncoder.encode(segment, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20"))
				.reduce((left, right) -> left + "/" + right)
				.orElse("");
	}

	/**
	 * Whose session this is.
	 *
	 * <p>Staff may open a package on a learner's behalf when supporting them. A
	 * learner is always themselves, whatever the request claims.
	 */
	private UUID resolveLearner(User currentUser, UUID requestedLearnerId) {
		boolean isStaff = currentUser.getRole() == UserRole.ADMIN
				                  || currentUser.getRole() == UserRole.SUPER_ADMIN
				                  || currentUser.getRole() == UserRole.TEACHER;

		if (isStaff && requestedLearnerId != null) {
			return requestedLearnerId;
		}
		return currentUser.getId();
	}

	private void upsertEnrollment(UUID scormContentId, UUID learnerId, ScormSession session, boolean isNewSession) {
		ScormEnrollment enrollment = scormEnrollmentRepository
				.findByScormContentIdAndLearnerId(scormContentId, learnerId)
				.orElseGet(() -> ScormEnrollment.builder()
						.scormContentId(scormContentId)
						.learnerId(learnerId)
						.currentSessionId(session.getId())
						.status(ScormSessionStatus.ACTIVE)
						.progress(0)
						.score(null)
						.attemptCount(0)
						.startedAt(Instant.now())
						.lastLaunchAt(Instant.now())
						.completedAt(null)
						.build());

		enrollment.setCurrentSessionId(session.getId());
		enrollment.setStatus(session.getStatus());
		enrollment.setProgress(session.getProgress() != null ? session.getProgress() : 0);
		enrollment.setScore(session.getScore());
		enrollment.setLastLaunchAt(Instant.now());
		if (isNewSession) {
			int attemptCount = enrollment.getAttemptCount() != null ? enrollment.getAttemptCount() : 0;
			enrollment.setAttemptCount(attemptCount + 1);
		}
		scormEnrollmentRepository.save(enrollment);
		scormAssignmentService.syncFromSession(scormContentId, learnerId, session, isNewSession);
	}

	private void syncEnrollmentAfterSessionUpdate(ScormSession session) {
		scormEnrollmentRepository.findByScormContentIdAndLearnerId(session.getScormContentId(), session.getLearnerId())
				.ifPresent(enrollment -> {
					enrollment.setCurrentSessionId(session.getId());
					enrollment.setStatus(session.getStatus());
					enrollment.setProgress(session.getProgress() != null ? session.getProgress() : 0);
					enrollment.setScore(session.getScore());
					enrollment.setLastLaunchAt(Instant.now());
					if (session.getCompletedAt() != null) {
						enrollment.setCompletedAt(session.getCompletedAt());
					}
					scormEnrollmentRepository.save(enrollment);
					scormAssignmentService.syncFromSession(session.getScormContentId(), session.getLearnerId(), session, false);
				});
	}

	private void persistProgressSnapshot(ScormSession session) {
		ScormProgress snapshot = ScormProgress.builder()
				.scormSessionId(session.getId())
				.progress(session.getProgress())
				.score(session.getScore())
				.location(session.getLocation())
				.suspendData(session.getSuspendData())
				.successStatus(session.getSuccessStatus())
				.completionStatus(session.getCompletionStatus())
				.durationSeconds(session.getDurationSeconds())
				.build();
		scormProgressRepository.save(snapshot);
	}

	private void issueCertificateIfCompleted(ScormSession session, ScormContent content) {
		if (session.getStatus() != ScormSessionStatus.COMPLETED) {
			return;
		}

		String learnerEmail = userRepository.findById(session.getLearnerId())
				.map(user -> user.getEmail() == null ? "" : user.getEmail().trim())
				.orElse("");
		if (learnerEmail.isBlank()) {
			log.warn("Skipping SCORM certificate issuance because learner email is blank for session {}", session.getId());
			return;
		}

		String recipientName = profileRepository.findByEmail(learnerEmail)
				.map(Profile::getFullName)
				.map(String::trim)
				.filter(name -> !name.isBlank())
				.orElseGet(() -> userRepository.findById(session.getLearnerId())
						.map(user -> DisplayNames.join(user.getFirstName(), user.getLastName()))
						.orElse(""));

		if (recipientName.isBlank()) {
			log.warn("Skipping SCORM certificate issuance for learner {} because recipient name is blank", learnerEmail);
			return;
		}

		LocalDate issueDate = session.getCompletedAt() != null
				? session.getCompletedAt().atZone(ZoneId.systemDefault()).toLocalDate()
				: LocalDate.now();
		Long completionDurationMinutes = content.getEstimatedDuration();

		certificateService.issueCertificateForCompletion(
				recipientName,
				content.getTitle(),
				issueDate,
				completionDurationMinutes,
				session.getLearnerId(),
				"SCORM_SESSION",
				session.getId()
		);
		log.info("SCORM certificate issued or already existed for learner '{}' and content '{}'", recipientName, content.getTitle());
	}
}
