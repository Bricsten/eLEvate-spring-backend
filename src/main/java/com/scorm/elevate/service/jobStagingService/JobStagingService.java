package com.scorm.elevate.service.jobStagingService;

import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.utils.stagedMultipartFile.StagedMultipartFile;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Holds uploaded bytes on disk between the request that received them and the
 * worker that processes them.
 *
 * <p>Each job gets its own directory so cleanup is a single recursive delete and
 * one job can never read another's files.
 */
@Slf4j
@Service
public class JobStagingService {

	private final Path root;

	/**
	 * Staged files are deleted when their job finishes. This sweep only catches
	 * directories orphaned by a crash between staging and completion.
	 */
	private static final Duration ORPHAN_AGE = Duration.ofHours(24);

	/**
	 * Resolved in Java rather than as a nested property default: a placeholder
	 * that fails to resolve stops the application from starting, and the
	 * temporary directory is not worth that risk.
	 */
	public JobStagingService(@Value("${jobs.staging-dir:}") String stagingDir) {
		this.root = (stagingDir == null || stagingDir.isBlank())
				? Paths.get(System.getProperty("java.io.tmpdir"), "elevate-job-staging")
				: Paths.get(stagingDir);
	}

	/** The directory this job's files live in. Created on demand. */
	public Path directoryFor(UUID jobId) {
		Path directory = root.resolve(jobId.toString());
		try {
			Files.createDirectories(directory);
		} catch (IOException e) {
			throw new IllegalStateException("Could not create the upload staging directory: " + e.getMessage(), e);
		}
		return directory;
	}

	/**
	 * Copies an uploaded part into this job's directory.
	 *
	 * @return the staged path, or null when nothing was uploaded for this field.
	 */
	public Path stage(UUID jobId, MultipartFile file, String fieldName) {
		if (file == null || file.isEmpty()) {
			return null;
		}

		Path target = directoryFor(jobId).resolve(fieldName + "-" + sanitize(file.getOriginalFilename()));
		try (InputStream in = file.getInputStream()) {
			Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new BadRequestException("The upload could not be saved for processing: " + e.getMessage());
		}
		return target;
	}

	/** Rebuilds a MultipartFile over a previously staged path. */
	public StagedMultipartFile reopen(String path, String fieldName, String originalFilename, String contentType) {
		Path staged = Paths.get(path);
		if (!Files.isReadable(staged)) {
			throw new IllegalStateException(
					"The uploaded file is no longer available on the server. Please upload it again."
			);
		}
		return new StagedMultipartFile(staged, fieldName, originalFilename, contentType);
	}

	public boolean exists(String path) {
		return path != null && Files.isReadable(Paths.get(path));
	}

	/** Removes everything staged under this id. Safe to call more than once. */
	public void discard(UUID stagingId) {
		if (stagingId != null) {
			deleteRecursively(root.resolve(stagingId.toString()));
		}
	}

	/**
	 * Removes the staging directory holding the given file.
	 *
	 * <p>The worker knows a job by its staged paths rather than by a staging id, so
	 * this is how a finished job cleans up after itself. Refuses to delete anything
	 * outside the staging root, so a corrupted payload cannot direct it elsewhere.
	 */
	public void discardContaining(String stagedFilePath) {
		if (stagedFilePath == null || stagedFilePath.isBlank()) {
			return;
		}

		Path directory = Paths.get(stagedFilePath).toAbsolutePath().normalize().getParent();
		if (directory == null || !directory.startsWith(root.toAbsolutePath().normalize())) {
			log.warn("Refusing to clean a staging path outside the staging root: {}", stagedFilePath);
			return;
		}
		deleteRecursively(directory);
	}

	/** Deletes staging directories left behind by a crash. */
	public int sweepOrphans() {
		if (!Files.isDirectory(root)) {
			return 0;
		}

		Instant cutoff = Instant.now().minus(ORPHAN_AGE);
		int removed = 0;
		try (Stream<Path> entries = Files.list(root)) {
			for (Path directory : entries.toList()) {
				try {
					if (Files.getLastModifiedTime(directory).toInstant().isBefore(cutoff)) {
						deleteRecursively(directory);
						removed++;
					}
				} catch (IOException e) {
					log.warn("Could not inspect staging directory {}: {}", directory, e.getMessage());
				}
			}
		} catch (IOException e) {
			log.warn("Could not sweep the staging directory: {}", e.getMessage());
		}
		return removed;
	}

	private void deleteRecursively(Path directory) {
		if (!Files.exists(directory)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(directory)) {
			walk.sorted(Comparator.reverseOrder()).forEach(path -> {
				try {
					Files.deleteIfExists(path);
				} catch (IOException e) {
					log.warn("Could not delete staged file {}: {}", path, e.getMessage());
				}
			});
		} catch (IOException e) {
			log.warn("Could not clean staging directory {}: {}", directory, e.getMessage());
		}
	}

	/** Strips any path separators a client-supplied filename might carry. */
	private String sanitize(String filename) {
		if (filename == null || filename.isBlank()) {
			return "upload";
		}
		String base = Paths.get(filename).getFileName().toString();
		return base.replaceAll("[^A-Za-z0-9._-]", "_");
	}
}
