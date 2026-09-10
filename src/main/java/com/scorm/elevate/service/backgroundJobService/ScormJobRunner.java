package com.scorm.elevate.service.backgroundJobService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.backgroundJob.ScormJobPayload;
import com.scorm.elevate.dtos.scormContent.CreateScormContentRequestDto;
import com.scorm.elevate.dtos.scormContent.CreateScormContentResponseDto;
import com.scorm.elevate.dtos.scormContent.ImportScormContentRequestDto;
import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.service.jobStagingService.JobStagingService;
import com.scorm.elevate.service.scormContentService.ScormContentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Turns a queued SCORM job back into a service call.
 *
 * <p>Rebuilds the request DTO over the staged files and runs the same code path
 * the synchronous endpoint used, so the two cannot drift apart.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScormJobRunner {

	private final ScormContentService scormContentService;
	private final JobStagingService jobStagingService;
	private final BackgroundJobService backgroundJobService;
	private final ObjectMapper objectMapper;

	/**
	 * Runs one job to completion.
	 *
	 * @return the id of the package produced
	 */
	public UUID run(BackgroundJob job) throws Exception {
		ScormJobPayload payload = objectMapper.readValue(job.getPayloadJson(), ScormJobPayload.class);
		JobProgressReporter progress = (percent, stage) ->
				backgroundJobService.reportProgress(job.getId(), percent, stage);

		MultipartFile packageFile = jobStagingService.reopen(
				payload.packagePath(), "uploadPackages", payload.packageFilename(), payload.packageContentType()
		);
		MultipartFile thumbnailFile = payload.thumbnailPath() == null
				? null
				: jobStagingService.reopen(
						payload.thumbnailPath(), "thumbnail", payload.thumbnailFilename(), payload.thumbnailContentType()
				);

		CreateScormContentResponseDto created = switch (job.getJobType()) {
			case SCORM_PACKAGE_CREATE -> scormContentService.createScormPackage(
					toCreateRequest(payload, packageFile, thumbnailFile), progress
			);
			case SCORM_PACKAGE_IMPORT -> scormContentService.importScormPackage(
					toImportRequest(payload, packageFile, thumbnailFile), progress
			);
			// The queue carries other kinds of work now. Anything routed here that is
			// not a package is a dispatch mistake, not something to guess at.
			default -> throw new IllegalStateException(
					"ScormJobRunner cannot run a " + job.getJobType() + " job"
			);
		};

		// The wizard used to create the package and then set its status in a second
		// request. Doing it here keeps that in one unit of work the author can watch.
		ScormStatus target = payload.targetStatus();
		if (target != null && target != ScormStatus.OTHERS && target != created.status()) {
			progress.report(97, "Applying " + target.name().toLowerCase() + " status");
			scormContentService.changeStatus(created.id(), target);
		}

		return created.id();
	}

	private CreateScormContentRequestDto toCreateRequest(
			ScormJobPayload payload, MultipartFile packageFile, MultipartFile thumbnailFile
	) {
		return new CreateScormContentRequestDto(
				payload.title(),
				payload.description(),
				payload.packageVersion(),
				payload.scormVersion(),
				payload.category(),
				payload.difficulty(),
				payload.estimatedDuration(),
				payload.tags(),
				packageFile,
				payload.authorName(),
				payload.organization(),
				payload.language(),
				payload.keywords(),
				payload.visibility(),
				thumbnailFile,
				payload.draftId()
		);
	}

	private ImportScormContentRequestDto toImportRequest(
			ScormJobPayload payload, MultipartFile packageFile, MultipartFile thumbnailFile
	) {
		return new ImportScormContentRequestDto(
				packageFile,
				thumbnailFile,
				payload.title(),
				payload.description(),
				payload.packageVersion(),
				payload.scormVersion(),
				payload.category(),
				payload.difficulty(),
				payload.estimatedDuration(),
				payload.tags(),
				payload.authorName(),
				payload.organization(),
				payload.language(),
				payload.keywords(),
				payload.targetStatus()
		);
	}
}
