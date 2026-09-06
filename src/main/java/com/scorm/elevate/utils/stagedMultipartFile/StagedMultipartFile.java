package com.scorm.elevate.utils.stagedMultipartFile;

import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * A {@link MultipartFile} backed by a file on disk rather than by the request.
 *
 * <p>Tomcat frees an uploaded part as soon as the request completes, so a worker
 * that runs after the response has been sent cannot read the original. Staging
 * the bytes and wrapping them here lets the existing package-creation code run
 * unchanged on a background thread.
 */
public class StagedMultipartFile implements MultipartFile {

	private final Path path;
	private final String name;
	private final String originalFilename;
	private final String contentType;

	public StagedMultipartFile(Path path, String name, String originalFilename, String contentType) {
		this.path = path;
		this.name = name;
		this.originalFilename = originalFilename;
		this.contentType = contentType;
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public String getOriginalFilename() {
		return originalFilename;
	}

	@Override
	public String getContentType() {
		return contentType;
	}

	@Override
	public boolean isEmpty() {
		return getSize() == 0;
	}

	@Override
	public long getSize() {
		try {
			return Files.exists(path) ? Files.size(path) : 0L;
		} catch (IOException e) {
			return 0L;
		}
	}

	@Override
	public byte[] getBytes() throws IOException {
		return Files.readAllBytes(path);
	}

	@Override
	public InputStream getInputStream() throws IOException {
		return new FileInputStream(path.toFile());
	}

	@Override
	public void transferTo(File destination) throws IOException {
		Files.copy(path, destination.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
	}

	public Path getPath() {
		return path;
	}
}
