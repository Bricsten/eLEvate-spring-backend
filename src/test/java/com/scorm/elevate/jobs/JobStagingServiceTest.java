package com.scorm.elevate.jobs;

import com.scorm.elevate.service.jobStagingService.JobStagingService;
import com.scorm.elevate.utils.inMemoryMultipartFile.InMemoryMultipartFile;
import com.scorm.elevate.utils.stagedMultipartFile.StagedMultipartFile;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Staging is what lets an upload outlive its request. If it loses bytes, or
 * leaks them between jobs, the queue is worse than the synchronous call it
 * replaced.
 */
class JobStagingServiceTest {

	@TempDir
	Path root;

	private JobStagingService service;

	@BeforeEach
	void setUp() {
		service = new JobStagingService(root.toString());
	}

	private InMemoryMultipartFile upload(String filename, String content) {
		return new InMemoryMultipartFile(
				content.getBytes(StandardCharsets.UTF_8), "uploadPackages", filename, "application/zip"
		);
	}

	@Test
	void stagedBytesSurviveTheRequestAndReadBackIntact() throws Exception {
		UUID jobId = UUID.randomUUID();

		Path staged = service.stage(jobId, upload("course.zip", "PK-package-bytes"), "package");
		StagedMultipartFile reopened = service.reopen(staged.toString(), "uploadPackages", "course.zip", "application/zip");

		assertThat(new String(reopened.getBytes(), StandardCharsets.UTF_8)).isEqualTo("PK-package-bytes");
		assertThat(reopened.getSize()).isEqualTo(16);
		assertThat(reopened.isEmpty()).isFalse();
		assertThat(reopened.getOriginalFilename()).isEqualTo("course.zip");
	}

	@Test
	void nothingIsStagedForAnAbsentOrEmptyPart() {
		UUID jobId = UUID.randomUUID();

		assertThat(service.stage(jobId, null, "thumbnail")).isNull();
		assertThat(service.stage(jobId, upload("empty.png", ""), "thumbnail")).isNull();
	}

	@Test
	void eachJobGetsItsOwnDirectory() {
		UUID first = UUID.randomUUID();
		UUID second = UUID.randomUUID();

		Path a = service.stage(first, upload("a.zip", "aaa"), "package");
		Path b = service.stage(second, upload("b.zip", "bbb"), "package");

		// One job must never be able to read another's upload.
		assertThat(a.getParent()).isNotEqualTo(b.getParent());
	}

	@Test
	void aClientSuppliedFilenameCannotEscapeTheStagingDirectory() {
		UUID jobId = UUID.randomUUID();

		Path staged = service.stage(jobId, upload("../../etc/passwd", "malicious"), "package");

		assertThat(staged.normalize()).startsWith(root.resolve(jobId.toString()).normalize());
		assertThat(staged.getFileName().toString()).doesNotContain("..");
	}

	@Test
	void discardingRemovesEverythingStagedForTheJob() {
		UUID jobId = UUID.randomUUID();
		Path staged = service.stage(jobId, upload("course.zip", "bytes"), "package");

		service.discard(jobId);

		assertThat(service.exists(staged.toString())).isFalse();
		assertThat(Files.exists(root.resolve(jobId.toString()))).isFalse();
	}

	@Test
	void cleanupByPathRemovesTheContainingDirectory() {
		UUID jobId = UUID.randomUUID();
		Path staged = service.stage(jobId, upload("course.zip", "bytes"), "package");

		service.discardContaining(staged.toString());

		assertThat(Files.exists(root.resolve(jobId.toString()))).isFalse();
	}

	@Test
	void cleanupRefusesPathsOutsideTheStagingRoot() throws Exception {
		Path outsider = Files.createTempDirectory("not-staging");
		Path victim = Files.writeString(outsider.resolve("important.txt"), "keep me");

		// A corrupted payload must not be able to direct the cleaner elsewhere.
		service.discardContaining(victim.toString());

		assertThat(Files.exists(victim)).isTrue();
		Files.deleteIfExists(victim);
		Files.deleteIfExists(outsider);
	}

	@Test
	void reopeningAMissingFileFailsLoudly() {
		assertThatThrownBy(() -> service.reopen(root.resolve("gone.zip").toString(), "uploadPackages", "gone.zip", "application/zip"))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("no longer available");
	}

	@Test
	void existsReportsFalseForAMissingOrNullPath() {
		assertThat(service.exists(null)).isFalse();
		assertThat(service.exists(root.resolve("nothing-here.zip").toString())).isFalse();
	}
}
