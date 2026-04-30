package com.scorm.elevate.utils.localStorageService;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.List;
import java.util.UUID;
@Slf4j
@Service
public class LocalStorageService {

		private static final List<String> ALLOWED_VIDEO_TYPES = List.of(
				"video/mp4", "video/mpeg", "video/quicktime", "video/webm", "audio/mpeg", "audio/wav"
		);
		private static final List<String> ALLOWED_DOC_TYPES = List.of(
				"application/pdf",
				"application/vnd.ms-excel",
				"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
		);
		
		@Value("${app.local-storage.base-path:src/main/resources/uploads}")
		private String basePath;
		
		public String saveVideoOrAudio(MultipartFile file, String subFolder) {
			validateType(file, ALLOWED_VIDEO_TYPES,
					"Only MP4, MPEG, MOV, WEBM, MP3 and WAV files are allowed");
			return save(file, subFolder);
		}
		
		public String saveDocument(MultipartFile file, String subFolder) {
			validateType(file, ALLOWED_DOC_TYPES,
					"Only PDF, XLS and XLSX documents are allowed");
			return save(file, subFolder);
		}
		
		public void delete(String relativePath) {
			if (relativePath == null || relativePath.isBlank()) return;
			try {
				Path target = Paths.get(basePath).resolve(relativePath).normalize();
				Files.deleteIfExists(target);
				log.info("Deleted local file: {}", target);
			} catch (IOException ex) {
				log.warn("Could not delete local file {}: {}", relativePath, ex.getMessage());
			}
		}
		
		
		private String save(MultipartFile file, String subFolder) {
			try {
				String   filename  = UUID.randomUUID() + "_" + sanitize(file.getOriginalFilename());
				Path     directory = Paths.get(basePath, subFolder);
				Files.createDirectories(directory);
				Path target = directory.resolve(filename);
				Files.write(target, file.getBytes(), StandardOpenOption.CREATE_NEW);
				log.info("Saved file locally: {}", target);
				return subFolder + "/" + filename;
			} catch (IOException ex) {
				log.error("Local file save failed: {}", ex.getMessage());
				throw new BadRequestException("Failed to save file locally: " + ex.getMessage());
			}
		}
		
		private void validateType(MultipartFile file, List<String> allowed, String message) {
			if (file == null || file.isEmpty())
				throw new BadRequestException("File cannot be empty");
			if (!allowed.contains(file.getContentType()))
				throw new BadRequestException(message);
		}
		
		private String sanitize(String name) {
			return name == null ? "file" : name.replaceAll("[^a-zA-Z0-9._-]", "_");
		}
}