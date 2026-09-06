package com.scorm.elevate.service.backgroundJobService;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.backgroundJob.JobAcceptedDto;
import com.scorm.elevate.dtos.backgroundJob.ScormJobPayload;
import com.scorm.elevate.dtos.scormContent.CreateScormContentRequestDto;
import com.scorm.elevate.dtos.scormContent.ImportScormContentRequestDto;
import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.JobType;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.jobStagingService.JobStagingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.UUID;

/**
 * Accepts an upload and hands back a job to watch.
 *
 * <p>Staging happens on the request thread because the uploaded bytes only exist
 * there; everything after it is the worker's problem. That split is the point:
 * the request now lasts as long as the upload takes and no longer, instead of
 * also covering storage upload, manifest parsing and the database write.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScormJobSubmissionService {

	private final JobStagingService jobStagingService;
	private final BackgroundJobService backgroundJobService;
	private final ObjectMapper objectMapper;

	@Value("${api.version:v1}")
	private String apiVersion;

	public JobAcceptedDto submitCreate(CreateScormContentRequestDto request, UUID ownerId, ScormStatus targetStatus) {
		requirePackage(request.uploadPackages());

		// Named independently of the job row: staging can fail, and a directory is
		// cheaper to create than a row is to roll back.
		UUID stagingId = UUID.randomUUID();
		try {
			Path packagePath = jobStagingService.stage(stagingId, request.uploadPackages(), "package");
			Path thumbnailPath = jobStagingService.stage(stagingId, request.thumbnail(), "thumbnail");

			ScormJobPayload payload = new ScormJobPayload(
					request.title(),
					request.description(),
					request.packageVersion(),
					request.scormVersion(),
					request.category(),
					request.difficulty(),
					request.estimatedDuration(),
					request.tags(),
					request.authorName(),
					request.organization(),
					request.language(),
					request.keywords(),
					request.visibility(),
					request.draftId(),
					targetStatus,
					packagePath.toString(),
					request.uploadPackages().getOriginalFilename(),
					request.uploadPackages().getContentType(),
					thumbnailPath == null ? null : thumbnailPath.toString(),
					thumbnailPath == null ? null : request.thumbnail().getOriginalFilename(),
					thumbnailPath == null ? null : request.thumbnail().getContentType()
			);

			return accept(JobType.SCORM_PACKAGE_CREATE, stagingId, ownerId, request.title(), payload);
		} catch (RuntimeException e) {
			jobStagingService.discard(stagingId);
			throw e;
		}
	}

	public JobAcceptedDto submitImport(ImportScormContentRequestDto request, UUID ownerId) {
		requirePackage(request.uploadPackages());

		UUID stagingId = UUID.randomUUID();
		try {
			Path packagePath = jobStagingService.stage(stagingId, request.uploadPackages(), "package");
			Path thumbnailPath = jobStagingService.stage(stagingId, request.thumbnail(), "thumbnail");

			ScormJobPayload payload = new ScormJobPayload(
					request.title(),
					request.description(),
					request.packageVersion(),
					request.scormVersion(),
					request.category(),
					request.difficulty(),
					request.estimatedDuration(),
					request.tags(),
					request.authorName(),
					request.organization(),
					request.language(),
					request.keywords(),
					null,
					null,
					request.status(),
					packagePath.toString(),
					request.uploadPackages().getOriginalFilename(),
					request.uploadPackages().getContentType(),
					thumbnailPath == null ? null : thumbnailPath.toString(),
					thumbnailPath == null ? null : request.thumbnail().getOriginalFilename(),
					thumbnailPath == null ? null : request.thumbnail().getContentType()
			);

			String label = request.title() != null && !request.title().isBlank()
					? request.title()
					: request.uploadPackages().getOriginalFilename();

			return accept(JobType.SCORM_PACKAGE_IMPORT, stagingId, ownerId, label, payload);
		} catch (RuntimeException e) {
			jobStagingService.discard(stagingId);
			throw e;
		}
	}

	private JobAcceptedDto accept(JobType type, UUID stagingId, UUID ownerId, String label, ScormJobPayload payload) {
		String payloadJson;
		try {
			payloadJson = objectMapper.writeValueAsString(payload);
		} catch (JsonProcessingException e) {
			jobStagingService.discard(stagingId);
			throw new IllegalStateException("Could not record the upload for processing: " + e.getMessage(), e);
		}

		BackgroundJob job = backgroundJobService.enqueue(type, ownerId, label, payloadJson);
		return new JobAcceptedDto(job.getId(), job.getStatus(), "/api/" + apiVersion + "/jobs/" + job.getId());
	}

	private void requirePackage(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("A package file is required.");
		}
	}
}
