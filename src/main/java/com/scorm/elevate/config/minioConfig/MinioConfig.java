package com.scorm.elevate.config.minioConfig;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import io.minio.*;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class MinioConfig {

	private final MinioClient minioClient;

	@Value("${minio.bucket-name}")
	private String bucketName;

	@Value("${minio.public-url}")
	private String publicBaseUrl;

	@Value("${minio.endpoint}")
	private String endpoint;

	private static final String BASE_FOLDER = "student-fee-payment";

	private static final String PUBLIC_PREFIX = "public";

	private static final String PRIVATE_PREFIX = "private";

	/**
	 * Upload ceilings.
	 *
	 * <p>Documents sat at 10MB, which is under a scanned handbook and well under a
	 * slide deck with images in it, so course and SCORM authors could not upload
	 * their own material. Video at 50MB ruled out anything past a few minutes at a
	 * watchable bitrate.
	 *
	 * <p>All of these stay below the 200MB multipart request cap. Above it the
	 * connection is reset mid-upload and the author sees a hung request rather
	 * than a message telling them the file is too big.
	 */
	public static final long MAX_IMAGE_SIZE    = 10  * 1024 * 1024L;
	public static final long MAX_DOCUMENT_SIZE = 100 * 1024 * 1024L;
	public static final long MAX_VIDEO_SIZE    = 150 * 1024 * 1024L;
	public static final long MAX_ARCHIVE_SIZE  = 190 * 1024 * 1024L;

	/**
	 * Coursework is not the same shape as the documents this class was written
	 * for. A slide deck with images in it passes 10MB without trying, and the
	 * document allow-list had no PowerPoint entry at all, so a submission failed
	 * twice over: too large, and the wrong type.
	 */
	public static final long MAX_ASSIGNMENT_FILE_SIZE = 100 * 1024 * 1024L;
	public static final int DOCUMENT_ACCESS_WINDOW_DAYS = 90;
	private static final String ACCESS_EXPIRY_METADATA_KEY = "access-expires-at";

	private static final int MAX_PRESIGNED_EXPIRY_SECONDS = 7 * 24 * 60 * 60; // 7 days

	public static final int DEFAULT_DOCUMENT_EXPIRY_MINUTES = 30;
	public static final int DEFAULT_VIDEO_EXPIRY_MINUTES    = 120;

	public static final List<String> ALLOWED_IMAGE_TYPES = Arrays.asList(
			"image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif", "application/pdf"
	);
	public static final List<String> ALLOWED_DOCUMENT_TYPES = Arrays.asList(
			"application/pdf",
			"application/msword",
			"application/vnd.openxmlformats-officedocument.wordprocessingml.document",
			"application/vnd.ms-excel",
			"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
	);
	/**
	 * What a learner may hand in.
	 *
	 * <p>Deliberately broad: coursework arrives as slide decks, spreadsheets,
	 * scans, recordings and zipped project folders, and rejecting a file the
	 * learner was told to produce is worse than storing an unexpected one. Type
	 * is checked against this list and the extension, since browsers report
	 * Office formats inconsistently and some send nothing at all.
	 */
	public static final List<String> ALLOWED_ASSIGNMENT_TYPES = Arrays.asList(
			// Documents
			"application/pdf",
			"application/msword",
			"application/vnd.openxmlformats-officedocument.wordprocessingml.document",
			"application/rtf", "text/rtf",
			"application/vnd.oasis.opendocument.text",
			// Spreadsheets
			"application/vnd.ms-excel",
			"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
			"application/vnd.oasis.opendocument.spreadsheet",
			"text/csv",
			// Presentations -- absent before, which is what blocked PowerPoint
			"application/vnd.ms-powerpoint",
			"application/vnd.openxmlformats-officedocument.presentationml.presentation",
			"application/vnd.openxmlformats-officedocument.presentationml.slideshow",
			"application/vnd.oasis.opendocument.presentation",
			// Plain text and code
			"text/plain", "text/markdown",
			// Images, for photographed or scanned work
			"image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif", "image/heic", "image/tiff",
			// Archives, for multi-file submissions
			"application/zip", "application/x-zip-compressed", "application/x-7z-compressed",
			"application/x-rar-compressed", "application/gzip",
			// Recordings
			"audio/mpeg", "audio/mp3", "audio/wav", "audio/x-wav", "audio/mp4", "audio/x-m4a", "audio/webm",
			"video/mp4", "video/quicktime", "video/webm",
			// Browsers frequently send this for Office files and archives.
			"application/octet-stream"
	);

	/** Extensions accepted when the browser reports an unhelpful content type. */
	public static final List<String> ALLOWED_ASSIGNMENT_EXTENSIONS = Arrays.asList(
			"pdf", "doc", "docx", "rtf", "odt", "txt", "md",
			"xls", "xlsx", "ods", "csv",
			"ppt", "pptx", "ppsx", "odp",
			"jpg", "jpeg", "png", "webp", "gif", "heic", "tif", "tiff",
			"zip", "7z", "rar", "gz",
			"mp3", "wav", "m4a", "mp4", "mov", "webm"
	);

	public static final List<String> ALLOWED_ARCHIVE_TYPES = Arrays.asList(
			"application/zip", "application/x-zip-compressed", "application/octet-stream"
	);
	public static final List<String> ALLOWED_VIDEO_TYPES = Arrays.asList(
			"video/mp4", "video/mpeg", "video/quicktime", "video/webm"
	);

	public static final List<String> ALLOWED_AUDIO_TYPES = Arrays.asList(
			"audio/mpeg", "audio/mp3", "audio/wav", "audio/x-wav", "audio/ogg", "audio/webm", "audio/mp4", "audio/x-m4a", "audio/aac"
	);

	@PostConstruct
	public void ensureBucketExists() {
		try {
			boolean exists = minioClient.bucketExists(
					BucketExistsArgs.builder().bucket(bucketName).build()
			);
			if (!exists) {
				minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketName).build());
				log.info("Created MinIO bucket: {}", bucketName);
			}
			ensurePublicReadPolicy();
		} catch (Exception e) {
			log.error("Failed to verify/create MinIO bucket '{}': {}", bucketName, e.getMessage());
			throw new BadRequestException("MinIO bucket initialization failed", e);
		}
	}

	private void ensurePublicReadPolicy() {
		String policy = """
				{
				  "Version": "2012-10-17",
				  "Statement": [
				    {
				      "Effect": "Allow",
				      "Principal": { "AWS": ["*"] },
				      "Action": ["s3:GetObject"],
				      "Resource": ["arn:aws:s3:::%s/*"]
				    }
				  ]
				}
				""".formatted(bucketName);
		try {
			minioClient.setBucketPolicy(
					SetBucketPolicyArgs.builder()
							.bucket(bucketName)
							.config(policy)
							.build()
			);
			log.info("Applied public-read policy on MinIO bucket: {}", bucketName);
		} catch (Exception e) {
			log.warn("Could not apply public-read policy on bucket '{}': {}", bucketName, e.getMessage());
		}
	}

	public String uploadProfilePicture(MultipartFile file, UUID entityId) {
		validateImage(file, "Profile picture");
		return uploadPublic(file, BASE_FOLDER + "/profile-pictures", "profile_" + entityId);
	}

	public String uploadImage(MultipartFile file, String subFolder, String publicIdPrefix, String fieldName) {
		validateImage(file, fieldName);
		return uploadPublic(file, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public String uploadDocument(MultipartFile file, String subFolder, String publicIdPrefix) {
		validateDocument(file);
		return uploadPrivate(file, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	/**
	 * Stores a learner's or author's coursework file.
	 *
	 * <p>Separate from uploadDocument because coursework has different limits and
	 * a much wider set of acceptable formats; routing it through the document
	 * path is what capped submissions at 10MB and rejected slide decks.
	 */
	public String uploadAssignmentFile(MultipartFile file, String subFolder, String publicIdPrefix) {
		validateAssignmentFile(file);
		return uploadPrivate(file, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public void validateAssignmentFile(MultipartFile file) {
		validateNotEmpty(file);
		validateSize(file, MAX_ASSIGNMENT_FILE_SIZE, "Attachment");

		String mimeType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(java.util.Locale.ROOT);
		String extension = extractExtension(file).toLowerCase(java.util.Locale.ROOT);

		// Either signal is enough. Browsers report Office formats inconsistently,
		// and refusing a valid .pptx because Chrome sent octet-stream would be a
		// failure the learner cannot diagnose or work around.
		boolean typeAllowed = ALLOWED_ASSIGNMENT_TYPES.contains(mimeType)
				|| mimeType.startsWith("image/")
				|| mimeType.startsWith("audio/")
				|| mimeType.startsWith("video/")
				|| mimeType.startsWith("text/");
		boolean extensionAllowed = !extension.isBlank() && ALLOWED_ASSIGNMENT_EXTENSIONS.contains(extension);

		if (!typeAllowed && !extensionAllowed) {
			throw new BadRequestException(
					"That file type is not accepted. You can attach documents, slide decks, spreadsheets, "
							+ "images, audio, video, or a zip archive."
			);
		}
	}

	public String uploadArchive(MultipartFile file, String subFolder, String publicIdPrefix) {
		validateArchive(file);
		return uploadPrivate(file, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public String uploadVideo(MultipartFile file, String subFolder, String publicIdPrefix) {
		validateVideo(file);
		return uploadPrivate(file, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public String getPresignedUrl(String objectKey, int expiryMinutes) {
		if (objectKey == null || objectKey.isBlank()) {
			throw new BadRequestException("Object key cannot be empty");
		}
		ensureAccessWindowValid(objectKey);

		int clampedSeconds = (int) Math.min(
				TimeUnit.MINUTES.toSeconds(expiryMinutes),
				MAX_PRESIGNED_EXPIRY_SECONDS
		);
		try {
			return minioClient.getPresignedObjectUrl(
					GetPresignedObjectUrlArgs.builder()
							.method(Http.Method.GET)
							.bucket(bucketName)
							.object(objectKey)
							.expiry(clampedSeconds, TimeUnit.SECONDS)
							.build()
			);
		} catch (Exception e) {
			log.error("Failed to generate presigned URL for '{}': {}", objectKey, e.getMessage());
			throw new BadRequestException("Could not generate file access URL");
		}
	}

    private void ensureAccessWindowValid(String objectKey) {
        String normalizedKey = normalizeObjectKey(objectKey);
        try {
            StatObjectResponse stat = minioClient.statObject(
                    StatObjectArgs.builder().bucket(bucketName).object(normalizedKey).build()
            );

            Set<String> expiryValues = stat.userMetadata().get(ACCESS_EXPIRY_METADATA_KEY);
            String expiryRaw = (expiryValues == null || expiryValues.isEmpty())
                    ? null
                    : expiryValues.iterator().next();

            if (expiryRaw == null || expiryRaw.isBlank()) {
                return;
            }

            LocalDateTime expiresAt = LocalDateTime.parse(expiryRaw);
            if (LocalDateTime.now().isAfter(expiresAt)) {
                throw new BadRequestException(
                        "Access window for this file expired on " + expiresAt
                );
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            log.warn("Could not verify access window for '{}' (normalized: '{}'): {} — allowing access",
                    objectKey, normalizedKey, e.getMessage());
        }
    }

    private String normalizeObjectKey(String objectKeyOrUrl) {
        if (objectKeyOrUrl == null || objectKeyOrUrl.isBlank()) {
            return objectKeyOrUrl;
        }
        if (objectKeyOrUrl.startsWith("http://") || objectKeyOrUrl.startsWith("https://")) {
            String extracted = extractObjectKey(objectKeyOrUrl);
            return extracted != null ? extracted : objectKeyOrUrl;
        }
        return objectKeyOrUrl;
    }

	public String getDocumentPresignedUrl(String objectKey) {
		return getPresignedUrl(objectKey, DEFAULT_DOCUMENT_EXPIRY_MINUTES);
	}

	public String getVideoPresignedUrl(String objectKey) {
		return getPresignedUrl(objectKey, DEFAULT_VIDEO_EXPIRY_MINUTES);
	}

	/**
	 * Upload mixed media for SCORM authoring (images, video, audio, documents).
	 */
	public String uploadScormAsset(MultipartFile file, String subFolder, String publicIdPrefix) {
		validateScormAsset(file);
		return uploadPublic(file, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public void validateScormAsset(MultipartFile file) {
		validateNotEmpty(file);
		String mimeType = file.getContentType() != null ? file.getContentType().toLowerCase() : "";

		if (ALLOWED_IMAGE_TYPES.contains(mimeType) || mimeType.startsWith("image/")) {
			validateSize(file, MAX_IMAGE_SIZE, "Image");
			return;
		}
		if (ALLOWED_VIDEO_TYPES.contains(mimeType) || mimeType.startsWith("video/")) {
			validateSize(file, MAX_VIDEO_SIZE, "Video");
			return;
		}
		if (ALLOWED_AUDIO_TYPES.contains(mimeType) || mimeType.startsWith("audio/")) {
			validateSize(file, MAX_DOCUMENT_SIZE, "Audio");
			return;
		}
		if (ALLOWED_DOCUMENT_TYPES.contains(mimeType) || ALLOWED_ARCHIVE_TYPES.contains(mimeType)) {
			validateSize(file, MAX_ARCHIVE_SIZE, "Document");
			return;
		}

		throw new BadRequestException(
				"Unsupported asset type. Upload an image, video, audio, PDF/Office document, or ZIP " +
						"(received: " + (file.getContentType() != null ? file.getContentType() : "unknown") + ")"
		);
	}

	public void deleteByUrl(String fileUrl) {
		if (fileUrl == null || fileUrl.isBlank()) return;
		deleteByKey(extractObjectKey(fileUrl));
	}

	public void deleteByKey(String objectKey) {
		if (objectKey == null || objectKey.isBlank()) {
			log.warn("Skipping MinIO delete — empty object key");
			return;
		}
		try {
			minioClient.removeObject(
					RemoveObjectArgs.builder().bucket(bucketName).object(objectKey).build()
			);
			log.info("Deleted from MinIO: {}", objectKey);
		} catch (Exception e) {
			log.warn("Failed to delete from MinIO: {}", e.getMessage());
		}
	}

	public byte[] downloadBytes(String objectKeyOrUrl) {
		if (objectKeyOrUrl == null || objectKeyOrUrl.isBlank()) {
			throw new BadRequestException("File reference cannot be empty");
		}
		String objectKey = objectKeyOrUrl.startsWith("http")
				? extractObjectKey(objectKeyOrUrl)
				: objectKeyOrUrl;
		if (objectKey == null || objectKey.isBlank()) {
			throw new BadRequestException("Could not resolve storage object for: " + objectKeyOrUrl);
		}
		try (InputStream stream = minioClient.getObject(
				GetObjectArgs.builder().bucket(bucketName).object(objectKey).build()
		)) {
			return stream.readAllBytes();
		} catch (Exception e) {
			log.error("MinIO download failed: {}", e.getMessage());
			throw new BadRequestException("File download failed: " + e.getMessage());
		}
	}


	private String uploadPublic(MultipartFile file, String folder, String publicId) {
		String objectKey = putObject(file, PUBLIC_PREFIX + "/" + folder, publicId);
		String url = buildPublicUrl(objectKey);
		log.info("Uploaded PUBLIC to MinIO: bucket={} object={}", bucketName, objectKey);
		return url;
	}

	private String uploadPrivate(MultipartFile file, String folder, String publicId) {
		Map<String, String> metadata = new HashMap<>();
		metadata.put(ACCESS_EXPIRY_METADATA_KEY,
				LocalDateTime.now().plusDays(DOCUMENT_ACCESS_WINDOW_DAYS).toString());

		String objectKey = putObject(file, PRIVATE_PREFIX + "/" + folder, publicId, metadata);
		log.info("Uploaded PRIVATE to MinIO: bucket={} object={} accessExpiresAt={}",
				bucketName, objectKey, metadata.get(ACCESS_EXPIRY_METADATA_KEY));
		return objectKey;
	}

	private String putObject(MultipartFile file, String folder, String publicId) {
		return putObject(file, folder, publicId, null);
	}

	private String putObject(MultipartFile file, String folder, String publicId, Map<String, String> userMetadata) {
		String extension = extractExtension(file);
		String objectKey = folder + "/" + publicId + (extension.isBlank() ? "" : "." + extension);

		try (InputStream inputStream = file.getInputStream()) {
			PutObjectArgs.Builder argsBuilder = PutObjectArgs.builder()
					.bucket(bucketName)
					.object(objectKey)
					.stream(inputStream, file.getSize(), -1L)
					.contentType(file.getContentType());

			if (userMetadata != null && !userMetadata.isEmpty()) {
				argsBuilder.userMetadata(userMetadata);
			}

			minioClient.putObject(argsBuilder.build());
		} catch (IOException e) {
			log.error("MinIO upload failed: {}", e.getMessage());
			throw new BadRequestException("File upload failed: " + e.getMessage());
		} catch (Exception e) {
			log.error("MinIO upload failed: {}", e.getMessage());
			throw new BadRequestException("File upload failed: " + e.getMessage());
		}
		return objectKey;
	}

	private String buildPublicUrl(String objectKey) {
		String base = (publicBaseUrl != null && !publicBaseUrl.isBlank()) ? publicBaseUrl : endpoint;
		return base.replaceAll("/$", "") + "/" + bucketName + "/" + objectKey;
	}

	/**
	 * Extracts the object key from a stored media value (a full — possibly expired —
	 * presigned URL, or a plain key). Presigned URLs must never be persisted and served
	 * directly since they expire; callers store the key and re-sign on read via this.
	 */
	public String extractObjectKey(String fileUrl) {
		if (fileUrl == null || fileUrl.isBlank()) {
			return fileUrl;
		}
		try {
			String cleanUrl = fileUrl.split("\\?")[0];
			String marker = "/" + bucketName + "/";
			int bucketIndex = cleanUrl.indexOf(marker);
			if (bucketIndex == -1) {
				log.warn("Could not locate bucket segment in URL: {}", fileUrl);
				return null;
			}
			return cleanUrl.substring(bucketIndex + marker.length());
		} catch (Exception e) {
			log.warn("Failed to extract object key from URL: {} — {}", fileUrl, e.getMessage());
			return null;
		}
	}

	public void validateImage(MultipartFile file, String fieldName) {
		validateNotEmpty(file);
		validateSize(file, MAX_IMAGE_SIZE, fieldName);
		validateMimeType(file, ALLOWED_IMAGE_TYPES,
				fieldName + " must be an image or PDF. Only JPEG, JPG, PNG, WEBP, GIF and PDF are allowed " +
						"(received: " + (file.getContentType() != null ? file.getContentType() : "unknown") + ")"
		);
	}

	public void validateDocument(MultipartFile file) {
		validateNotEmpty(file);
		validateSize(file, MAX_DOCUMENT_SIZE, "Document");
		validateMimeType(file, ALLOWED_DOCUMENT_TYPES,
				"Only PDF, Word (.doc/.docx) and Excel (.xls/.xlsx) files are allowed"
		);
	}

	public void validateVideo(MultipartFile file) {
		validateNotEmpty(file);
		validateSize(file, MAX_VIDEO_SIZE, "Video");
		validateMimeType(file, ALLOWED_VIDEO_TYPES,
				"Only MP4, MPEG, MOV and WEBM videos are allowed"
		);
	}

	public void validateArchive(MultipartFile file) {
		validateNotEmpty(file);
		validateSize(file, MAX_ARCHIVE_SIZE, "Archive");
		validateMimeType(file, ALLOWED_ARCHIVE_TYPES,
				"Only ZIP archives are allowed for SCORM package import"
		);
	}

	public String uploadImageFromPath(File file, String contentType, String subFolder, String publicIdPrefix) {
		validateFileSize(file.length(), MAX_IMAGE_SIZE, "Image");
		validateFileMimeType(contentType, ALLOWED_IMAGE_TYPES,
				"Image must be JPEG, JPG, PNG, WEBP, GIF or PDF (received: " + contentType + ")");
		return uploadPublicFromFile(file, contentType, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public String uploadDocumentFromPath(File file, String contentType, String subFolder, String publicIdPrefix) {
		validateFileSize(file.length(), MAX_DOCUMENT_SIZE, "Document");
		validateFileMimeType(contentType, ALLOWED_DOCUMENT_TYPES,
				"Only PDF, Word (.doc/.docx) and Excel (.xls/.xlsx) files are allowed");
		return uploadPrivateFromFile(file, contentType, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public String uploadVideoFromPath(File file, String contentType, String subFolder, String publicIdPrefix) {
		validateFileSize(file.length(), MAX_VIDEO_SIZE, "Video");
		validateFileMimeType(contentType, ALLOWED_VIDEO_TYPES, "Only MP4, MPEG, MOV and WEBM videos are allowed");
		return uploadPrivateFromFile(file, contentType, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	public String uploadArchiveFromPath(File file, String contentType, String subFolder, String publicIdPrefix) {
		validateFileSize(file.length(), MAX_ARCHIVE_SIZE, "Archive");
		validateFileMimeType(contentType, ALLOWED_ARCHIVE_TYPES, "Only ZIP archives are allowed for SCORM package import");
		return uploadPrivateFromFile(file, contentType, BASE_FOLDER + "/" + subFolder, publicIdPrefix + "_" + UUID.randomUUID());
	}

	private String uploadPublicFromFile(File file, String contentType, String folder, String publicId) {
		String objectKey = putObjectFromFile(file, contentType, folder, publicId, null);
		String url = buildPublicUrl(objectKey);
		log.info("Uploaded PUBLIC (staged) to MinIO: bucket={} object={}", bucketName, objectKey);
		return url;
	}

	private String uploadPrivateFromFile(File file, String contentType, String folder, String publicId) {
		Map<String, String> metadata = new HashMap<>();
		metadata.put(ACCESS_EXPIRY_METADATA_KEY,
				LocalDateTime.now().plusDays(DOCUMENT_ACCESS_WINDOW_DAYS).toString());

		String objectKey = putObjectFromFile(file, contentType, folder, publicId, metadata);
		log.info("Uploaded PRIVATE (staged) to MinIO: bucket={} object={} accessExpiresAt={}",
				bucketName, objectKey, metadata.get(ACCESS_EXPIRY_METADATA_KEY));
		return objectKey;
	}

	private String putObjectFromFile(File file, String contentType, String folder, String publicId, Map<String, String> userMetadata) {
		String extension = extractExtensionFromFileName(file.getName());
		String objectKey = folder + "/" + publicId + (extension.isBlank() ? "" : "." + extension);

		try (InputStream inputStream = new java.io.FileInputStream(file)) {
			PutObjectArgs.Builder argsBuilder = PutObjectArgs.builder()
					.bucket(bucketName)
					.object(objectKey)
					.stream(inputStream, file.length(), -1L)
					.contentType(contentType);

			if (userMetadata != null && !userMetadata.isEmpty()) {
				argsBuilder.userMetadata(userMetadata);
			}

			minioClient.putObject(argsBuilder.build());
		} catch (IOException e) {
			log.error("MinIO staged upload failed: {}", e.getMessage());
			throw new BadRequestException("File upload failed: " + e.getMessage());
		} catch (Exception e) {
			log.error("MinIO staged upload failed: {}", e.getMessage());
			throw new BadRequestException("File upload failed: " + e.getMessage());
		}
		return objectKey;
	}

	private void validateFileSize(long size, long maxSize, String fileType) {
		if (size > maxSize) {
			long mb = maxSize / (1024 * 1024);
			throw new BadRequestException(fileType + " size must not exceed " + mb + "MB");
		}
	}

	private void validateFileMimeType(String contentType, List<String> allowed, String message) {
		if (!allowed.contains(contentType)) {
			throw new BadRequestException(message);
		}
	}

	private String extractExtensionFromFileName(String fileName) {
		if (fileName != null && fileName.contains(".")) {
			return fileName.substring(fileName.lastIndexOf('.') + 1);
		}
		return "";
	}

	private void validateNotEmpty(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("File cannot be empty");
		}
	}

	private void validateSize(MultipartFile file, long maxSize, String fileType) {
		if (file.getSize() > maxSize) {
			long mb = maxSize / (1024 * 1024);
			throw new BadRequestException(fileType + " size must not exceed " + mb + "MB");
		}
	}

	private void validateMimeType(MultipartFile file, List<String> allowed, String message) {
		if (!allowed.contains(file.getContentType())) {
			throw new BadRequestException(message);
		}
	}

	private String extractExtension(MultipartFile file) {
		String original = file.getOriginalFilename();
		if (original != null && original.contains(".")) {
			return original.substring(original.lastIndexOf('.') + 1);
		}
		return "";
	}
}
