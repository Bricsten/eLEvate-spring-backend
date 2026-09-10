package com.scorm.elevate.service.backgroundJobService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.auth.BulkInviteResultDto;
import com.scorm.elevate.dtos.backgroundJob.BulkInvitePayload;
import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.service.userService.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Sends a batch of invitations off the request thread.
 *
 * <p>Inviting was done inside the HTTP request with a three second pause
 * between addresses, so twenty invitations took a minute -- past the browser's
 * timeout. The administrator saw the request fail while the server carried on
 * sending, which is why invitations "did not work" and yet sometimes arrived.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class BulkInviteJobRunner {

	private final UserService userService;
	private final ObjectMapper objectMapper;

	/** Reports the outcome so the tray can show what was sent, skipped and refused. */
	public String run(BackgroundJob job, JobProgressReporter progress) throws Exception {
		BulkInvitePayload payload = objectMapper.readValue(job.getPayloadJson(), BulkInvitePayload.class);
		BulkInviteResultDto result = userService.runBulkInvite(payload.emails(), progress);

		log.info("Bulk invite job {} finished: {} sent, {} skipped, {} failed",
				job.getId(), result.successCount(), result.skippedCount(), result.failedCount());

		return objectMapper.writeValueAsString(result);
	}
}
