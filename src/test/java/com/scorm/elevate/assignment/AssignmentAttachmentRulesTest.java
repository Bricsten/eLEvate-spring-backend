package com.scorm.elevate.assignment;

import com.scorm.elevate.config.minioConfig.MinioConfig;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Coursework arrives as slide decks, spreadsheets, scans and zipped folders.
 * Routing it through the document rules capped it at 10MB and accepted only PDF,
 * Word and Excel, so a PowerPoint failed twice over -- too large, and the wrong
 * type. These pin the rules that replaced them.
 */
class AssignmentAttachmentRulesTest {

	@Test
	void powerPointIsAccepted() {
		// The format learners reported being unable to submit at all.
		assertThat(MinioConfig.ALLOWED_ASSIGNMENT_TYPES)
				.contains("application/vnd.openxmlformats-officedocument.presentationml.presentation")
				.contains("application/vnd.ms-powerpoint");

		assertThat(MinioConfig.ALLOWED_ASSIGNMENT_EXTENSIONS).contains("ppt", "pptx");
	}

	@Test
	void theFormatsCourseworkActuallyArrivesInAreAccepted() {
		assertThat(MinioConfig.ALLOWED_ASSIGNMENT_EXTENSIONS)
				.contains("pdf", "docx", "xlsx", "csv")
				.contains("zip")
				.contains("jpg", "png")
				.contains("mp4", "mp3");
	}

	@Test
	void theLimitIsHighEnoughForARealSlideDeck() {
		// A deck with images in it passes 10MB without trying.
		assertThat(MinioConfig.MAX_ASSIGNMENT_FILE_SIZE).isEqualTo(100L * 1024 * 1024);
	}

	@Test
	void courseAndPackageMaterialIsNotHeldToTheOldDocumentCap() {
		// 10MB is under a scanned handbook and well under a slide deck with images,
		// so course and SCORM authors could not upload their own material either.
		assertThat(MinioConfig.MAX_DOCUMENT_SIZE).isGreaterThanOrEqualTo(100L * 1024 * 1024);
		assertThat(MinioConfig.MAX_VIDEO_SIZE).isGreaterThan(MinioConfig.MAX_DOCUMENT_SIZE);
	}

	@Test
	void everyCeilingStaysUnderTheMultipartRequestCap() {
		// Above the 200MB request cap the connection is reset mid-upload and the
		// author sees a hung request rather than "that file is too big".
		long requestCap = 200L * 1024 * 1024;

		assertThat(MinioConfig.MAX_IMAGE_SIZE).isLessThan(requestCap);
		assertThat(MinioConfig.MAX_DOCUMENT_SIZE).isLessThan(requestCap);
		assertThat(MinioConfig.MAX_VIDEO_SIZE).isLessThan(requestCap);
		assertThat(MinioConfig.MAX_ARCHIVE_SIZE).isLessThan(requestCap);
		assertThat(MinioConfig.MAX_ASSIGNMENT_FILE_SIZE).isLessThan(requestCap);
	}

	@Test
	void theAssignmentLimitSitsBelowTheRequestLimit() {
		// Tomcat's multipart cap is 200MB. If the assignment cap were above it the
		// connection would be reset mid-upload and the learner would see a hung
		// request rather than a message telling them the file is too big.
		assertThat(MinioConfig.MAX_ASSIGNMENT_FILE_SIZE).isLessThan(200L * 1024 * 1024);
	}

	@Test
	void everyAllowedExtensionIsPlausibleCoursework() {
		// Guards against pasting an over-broad list: no executables or scripts.
		assertThat(MinioConfig.ALLOWED_ASSIGNMENT_EXTENSIONS)
				.doesNotContain("exe", "bat", "cmd", "sh", "js", "dll", "msi");
	}
}
