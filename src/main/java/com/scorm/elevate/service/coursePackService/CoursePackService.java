package com.scorm.elevate.service.coursePackService;

import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.dtos.coursePack.DownloadPermissionDto;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.courseLesson.CourseLesson;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.question.Question;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.forbiddenException.ForbiddenException;
import com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Builds a single downloadable archive of everything in a course.
 *
 * <p>The "Download" control on the learner's course page was inert, and the one
 * on a lesson opened the video in a new tab rather than saving it: the browser
 * honours the download attribute only for same-origin files, and media is served
 * from object storage. Zipping server-side sidesteps that entirely and gives the
 * learner the whole course rather than one file at a time.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CoursePackService {

	private final CourseRepository courseRepository;
	private final CourseAssignmentRepository courseAssignmentRepository;
	private final UserRepository userRepository;
	private final MinioConfig minioConfig;

	/** Media beyond this is skipped, so one enormous course cannot exhaust memory. */
	private static final long MAX_PACK_BYTES = 500L * 1024 * 1024;

	/**
	 * Whether the signed-in user may take this course's material away.
	 *
	 * <p>One rule, asked for by the interface and enforced by the download
	 * endpoint, so the button and the answer cannot drift apart. Downloading used
	 * to be off only for the whole-course pack: the lesson player offered a
	 * Download button beside every lesson with no check at all, so any learner on
	 * any course could take a copy of any video or document in it.
	 *
	 * <p>Off unless the course allows it. The per-enrolment flag remains a way to
	 * give one learner an offline copy of a course that is otherwise closed --
	 * either grant is enough, and by default neither is set.
	 */
	@Transactional(readOnly = true)
	public DownloadPermissionDto downloadPermission(UUID courseId) {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			return new DownloadPermissionDto(false, "Sign in to download this course.");
		}

		User user = userRepository.findByEmail(authentication.getName()).orElse(null);
		if (user == null) {
			return new DownloadPermissionDto(false, "Sign in to download this course.");
		}

		// The people who publish the material can always take it away again.
		if (user.getRole() == UserRole.ADMIN
				    || user.getRole() == UserRole.SUPER_ADMIN
				    || user.getRole() == UserRole.TEACHER) {
			return new DownloadPermissionDto(true, null);
		}

		Course course = courseRepository.findById(courseId).orElse(null);
		if (course == null) {
			return new DownloadPermissionDto(false, "This course no longer exists.");
		}

		CourseAssignment enrolment = courseAssignmentRepository
				                             .findByCourseIdAndLearnerId(courseId, user.getId())
				                             .orElse(null);

		if (enrolment == null) {
			return new DownloadPermissionDto(false, "This course has not been shared with you.");
		}

		if (Boolean.TRUE.equals(enrolment.getAccessRevoked())) {
			return new DownloadPermissionDto(false, "Your access to this course has been withdrawn.");
		}

		boolean allowed = Boolean.TRUE.equals(course.getAllowDownload())
				                  || Boolean.TRUE.equals(enrolment.getCanDownload());

		return allowed
				       ? new DownloadPermissionDto(true, null)
				       : new DownloadPermissionDto(
				               false,
				               "This course cannot be downloaded. Ask your instructor if you need an offline copy."
				       );
	}

	/** Refuses the download when {@link #downloadPermission} says no. */
	public void assertCurrentUserCanDownload(UUID courseId) {
		DownloadPermissionDto permission = downloadPermission(courseId);
		if (!permission.allowed()) {
			throw new ForbiddenException(permission.reason());
		}
	}

	@Transactional(readOnly = true)
	public byte[] buildPack(UUID courseId) {
		Course course = courseRepository.findById(courseId)
				.orElseThrow(() -> new NotFoundException("Course not found: " + courseId));

		try (ByteArrayOutputStream out = new ByteArrayOutputStream();
		     ZipOutputStream zip = new ZipOutputStream(out)) {

			addText(zip, "README.txt", readme(course));
			addText(zip, "outline.md", outline(course));

			long written = 0;
			// Names already used, so two files called "video.mp4" cannot overwrite
			// one another inside the archive.
			Set<String> usedNames = new LinkedHashSet<>();

			List<Module> modules = course.getModules() == null ? List.of() : course.getModules();
			for (int m = 0; m < modules.size(); m++) {
				Module module = modules.get(m);
				String moduleFolder = String.format("%02d-%s", m + 1, slug(module.getTitle()));

				addText(zip, moduleFolder + "/module.md", moduleNotes(module));

				written = addMedia(zip, moduleFolder, module.getContentUrl(), usedNames, written);
				written = addMedia(zip, moduleFolder, module.getUploadVideo(), usedNames, written);

				List<CourseLesson> lessons = module.getLessons() == null ? List.of() : module.getLessons();
				for (int l = 0; l < lessons.size(); l++) {
					CourseLesson lesson = lessons.get(l);
					String lessonBase = String.format("%s/%02d-%s", moduleFolder, l + 1, slug(lesson.getTitle()));

					addText(zip, lessonBase + ".md", lessonNotes(lesson));
					written = addMedia(zip, lessonBase, lesson.getMediaUrl(), usedNames, written);
				}
			}

			zip.finish();
			return out.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException("Could not build the course pack: " + e.getMessage(), e);
		}
	}

	public String filenameFor(UUID courseId) {
		return courseRepository.findById(courseId)
				.map(course -> slug(course.getTitle()) + ".zip")
				.orElse("course.zip");
	}

	/**
	 * Adds one media file, skipping anything that cannot be fetched.
	 *
	 * <p>A missing or expired object must not fail the whole download: the learner
	 * is better served by a pack with one file missing than by no pack at all.
	 */
	private long addMedia(ZipOutputStream zip, String folder, String url, Set<String> usedNames, long written) {
		if (url == null || url.isBlank() || written >= MAX_PACK_BYTES) {
			return written;
		}

		try {
			byte[] bytes = minioConfig.downloadBytes(url);
			if (bytes == null || bytes.length == 0) {
				return written;
			}

			String name = uniqueName(folder + "/" + fileNameFrom(url), usedNames);
			zip.putNextEntry(new ZipEntry(name));
			zip.write(bytes);
			zip.closeEntry();
			return written + bytes.length;
		} catch (Exception e) {
			log.warn("Skipping {} in the course pack: {}", url, e.getMessage());
			return written;
		}
	}

	private String readme(Course course) {
		return """
				%s

				%s

				This archive contains the course materials: an outline, the notes for each
				module and lesson, and the media files that were uploaded with them.

				Quizzes are not included, since they are taken in the platform where your
				answers are recorded and count towards your certificate.
				""".formatted(
				safe(course.getTitle()),
				safe(course.getDescription())
		);
	}

	private String outline(Course course) {
		StringBuilder text = new StringBuilder("# " + safe(course.getTitle()) + "\n\n");
		text.append(safe(course.getDescription())).append("\n\n");

		List<Module> modules = course.getModules() == null ? List.of() : course.getModules();
		for (int m = 0; m < modules.size(); m++) {
			Module module = modules.get(m);
			text.append("## ").append(m + 1).append(". ").append(safe(module.getTitle())).append("\n");

			List<CourseLesson> lessons = module.getLessons() == null ? List.of() : module.getLessons();
			for (CourseLesson lesson : lessons) {
				text.append("   - ").append(safe(lesson.getTitle()));
				if (lesson.getDurationMinutes() != null) {
					text.append(" (").append(lesson.getDurationMinutes()).append(" min)");
				}
				text.append("\n");
			}

			int questions = module.getQuestions() == null ? 0 : module.getQuestions().size();
			if (questions > 0) {
				text.append("   - Quiz: ").append(questions).append(" question(s), taken in the platform\n");
			}
			text.append("\n");
		}
		return text.toString();
	}

	private String moduleNotes(Module module) {
		return "# " + safe(module.getTitle()) + "\n\n" + safe(module.getDescription()) + "\n";
	}

	private String lessonNotes(CourseLesson lesson) {
		StringBuilder text = new StringBuilder("# " + safe(lesson.getTitle()) + "\n\n");
		if (lesson.getSummary() != null && !lesson.getSummary().isBlank()) {
			text.append(lesson.getSummary()).append("\n\n");
		}
		if (lesson.getContentHtml() != null && !lesson.getContentHtml().isBlank()) {
			text.append(stripHtml(lesson.getContentHtml())).append("\n");
		}
		return text.toString();
	}

	/** Enough to make authored HTML readable as text; not a sanitiser. */
	private String stripHtml(String html) {
		return html
				.replaceAll("(?i)<br\\s*/?>", "\n")
				.replaceAll("(?i)</p>", "\n\n")
				.replaceAll("<[^>]+>", "")
				.replace("&nbsp;", " ")
				.replace("&amp;", "&")
				.replace("&lt;", "<")
				.replace("&gt;", ">")
				.trim();
	}

	private void addText(ZipOutputStream zip, String name, String content) throws IOException {
		zip.putNextEntry(new ZipEntry(name));
		zip.write(content.getBytes(StandardCharsets.UTF_8));
		zip.closeEntry();
	}

	/** Appends a counter when a name is already taken, rather than overwriting. */
	private String uniqueName(String name, Set<String> used) {
		if (used.add(name)) {
			return name;
		}

		int dot = name.lastIndexOf('.');
		String base = dot > 0 ? name.substring(0, dot) : name;
		String extension = dot > 0 ? name.substring(dot) : "";

		for (int i = 2; ; i++) {
			String candidate = base + "-" + i + extension;
			if (used.add(candidate)) {
				return candidate;
			}
		}
	}

	private String fileNameFrom(String url) {
		String withoutQuery = url.split("\\?")[0];
		String last = withoutQuery.substring(withoutQuery.lastIndexOf('/') + 1);
		return last.isBlank() ? "file" : last.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	private String slug(String value) {
		String base = value == null || value.isBlank() ? "course" : value;
		String slug = base.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
		return slug.isBlank() ? "course" : slug;
	}

	private String safe(String value) {
		return value == null ? "" : value;
	}
}
