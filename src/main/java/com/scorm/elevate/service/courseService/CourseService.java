package com.scorm.elevate.service.courseService;
import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.dtos.course.*;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.question.Question;
import com.scorm.elevate.entity.quiz.Quiz;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.courseMapper.CourseMapper;
import com.scorm.elevate.mappers.moduleMapper.ModuleMapper;
import com.scorm.elevate.mappers.questionMapper.QuestionMapper;
import com.scorm.elevate.mappers.quizMapper.QuizMapper;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.utils.courseSpecification.CourseSpecification;
import com.scorm.elevate.utils.localStorageService.LocalStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Slf4j
@Service
public class CourseService {

		private final CourseRepository    courseRepository;
		private final UserRepository      userRepository;
		private final CourseMapper        courseMapper;
		private final ModuleMapper moduleMapper;
		private final QuizMapper quizMapper;
		private final QuestionMapper questionMapper;
		private final MinioConfig minioConfig;
		private final LocalStorageService localStorageService;
		private final Executor            fileUploadExecutor;
		private final com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository courseAssignmentRepository;
		private final com.scorm.elevate.service.auditService.AuditService auditService;
		
		public CourseService(
				CourseRepository courseRepository,
				UserRepository userRepository,
				CourseMapper courseMapper,
				ModuleMapper moduleMapper,
				QuizMapper quizMapper,
				QuestionMapper questionMapper,
				MinioConfig minioConfig,
				LocalStorageService localStorageService,
				@Qualifier("fileUploadExecutor") Executor fileUploadExecutor,
				com.scorm.elevate.repository.courseAssignmentRepository.CourseAssignmentRepository courseAssignmentRepository,
				com.scorm.elevate.service.auditService.AuditService auditService
		) {
			this.courseRepository    = courseRepository;
			this.userRepository      = userRepository;
			this.courseMapper        = courseMapper;
			this.moduleMapper        = moduleMapper;
			this.quizMapper          = quizMapper;
			this.questionMapper      = questionMapper;
			this.minioConfig          = minioConfig;
			this.localStorageService = localStorageService;
			this.fileUploadExecutor  = fileUploadExecutor;
			this.courseAssignmentRepository = courseAssignmentRepository;
			this.auditService        = auditService;
		}

	@Transactional
	public CreateCourseResponseDto createCourse(
			CreateCourseRequestDto dto,
			MultipartFile uploadVideo,
			MultipartFile uploadQuiz
	) {
			log.info("Creating course: {}", dto.title());
			
			User owner = resolveCourseOwner(dto.teacherId());
			
			// ─── Upload files in parallel ──────────────────────────────────────────
			Course course = courseMapper.toEntity(dto);
			course.setTeacher(owner);
			course.setThumbnail(dto.thumbnail());
			if (course.getDifficulty() == null || course.getDifficulty().isBlank()) {
				course.setDifficulty("Beginner");
			}
			if (course.getVisibility() == null) {
				course.setVisibility(ContentVisibilityType.PRIVATE);
			}

			// Off unless the author asks for it. Leaving this to the column default
			// would still be off, but saying so here means a course created through
			// any path starts closed rather than depending on the schema.
			course.setAllowDownload(Boolean.TRUE.equals(dto.allowDownload()));
			
			boolean hasVideo = uploadVideo != null && !uploadVideo.isEmpty();
			boolean hasQuiz  = uploadQuiz != null && !uploadQuiz.isEmpty();
			
			if (hasVideo) {
				CompletableFuture<String> remoteVideoFuture = CompletableFuture.supplyAsync(
						() -> minioConfig.uploadVideo(
								uploadVideo, "courses/videos", "video_" + UUID.randomUUID()
						), fileUploadExecutor
				);
				CompletableFuture<String> localVideoFuture = CompletableFuture.supplyAsync(
						() -> localStorageService.saveVideoOrAudio(uploadVideo, "courses/videos"),
						fileUploadExecutor
				);
				CompletableFuture.allOf(remoteVideoFuture, localVideoFuture).join();
				course.setUploadVideo(remoteVideoFuture.join());
				course.setUploadVideoLocal(localVideoFuture.join());
			} else {
				course.setUploadVideo(null);
				course.setUploadVideoLocal(null);
			}
			
			if (hasQuiz) {
				CompletableFuture<String> remoteQuizFuture = CompletableFuture.supplyAsync(
						() -> minioConfig.uploadDocument(
								uploadQuiz, "courses/quizzes", "quiz_" + UUID.randomUUID()
						), fileUploadExecutor
				);
				CompletableFuture<String> localQuizFuture = CompletableFuture.supplyAsync(
						() -> localStorageService.saveDocument(uploadQuiz, "courses/quizzes"),
						fileUploadExecutor
				);
				CompletableFuture.allOf(remoteQuizFuture, localQuizFuture).join();
				course.setUploadQuiz(remoteQuizFuture.join());
				course.setUploadQuizLocal(localQuizFuture.join());
			} else {
				course.setUploadQuiz(null);
				course.setUploadQuizLocal(null);
			}
			
			if (dto.modules() != null && !dto.modules().isEmpty()) {
				course.setModules(buildModulesFor(course, dto.modules()));
			}

			Course saved = courseRepository.save(course);
			log.info("Course created — id: {}, owner: {}, modules: {}",
					saved.getId(), owner.getEmail(), saved.getModules().size());

		return resolveMediaUrls(courseMapper.toResponseDto(saved));
	}

	@Transactional
	public ModuleMediaUploadResponseDto uploadModuleMedia(MultipartFile file) {
			if (file == null || file.isEmpty()) {
				throw new BadRequestException("Module media file cannot be empty");
			}

			String contentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
			boolean isVideo = contentType.startsWith("video/");
			boolean isPdf = "application/pdf".equals(contentType) || file.getOriginalFilename() != null && file.getOriginalFilename().toLowerCase(Locale.ROOT).endsWith(".pdf");

			if (!isVideo && !isPdf) {
				throw new BadRequestException("Module media must be a video or PDF file");
			}

			String key = isVideo
					? minioConfig.uploadVideo(file, "courses/module-media/videos", "module_video")
					: minioConfig.uploadDocument(file, "courses/module-media/documents", "module_document");

		    String resolvedUrl = isVideo
				? minioConfig.getVideoPresignedUrl(key)
				: minioConfig.getDocumentPresignedUrl(key);

			return new ModuleMediaUploadResponseDto(
					resolvedUrl,
					file.getOriginalFilename(),
					file.getContentType(),
					isVideo ? "VIDEO" : "PDF"
			);
		}

		@Transactional
		public CourseThumbnailUploadResponseDto uploadCourseThumbnail(MultipartFile file) {
			if (file == null || file.isEmpty()) {
				throw new BadRequestException("Course thumbnail cannot be empty");
			}

			String contentType = file.getContentType() != null ? file.getContentType().toLowerCase(Locale.ROOT) : "";
			if (!contentType.startsWith("image/")) {
				throw new BadRequestException("Course thumbnail must be an image");
			}

			String url = minioConfig.uploadImage(file, "courses/thumbnails", "course_thumbnail", "Course thumbnail");
			return new CourseThumbnailUploadResponseDto(
					url,
					file.getOriginalFilename(),
					file.getContentType()
			);
		}

		@Transactional
		public List<CreateCourseResponseDto> bulkCreateCourses(
				List<CreateCourseRequestDto> dtos,
				List< MultipartFile > uploadVideos,
				List<MultipartFile> uploadQuizzes
		) {
			if (dtos == null || dtos.isEmpty())
				throw new BadRequestException("Course list must not be empty");
			if (dtos.size() > 50)
				throw new BadRequestException("Cannot upload more than 50 courses at once");
			
			log.info("Bulk creating {} courses", dtos.size());
			
			List<CompletableFuture<CreateCourseResponseDto>> futures = IntStream.range(0, dtos.size())
					                                                           .mapToObj(i -> {
						                                                           CreateCourseRequestDto dto = dtos.get(i);
						                                                           MultipartFile video = uploadVideos.get(i);
						                                                           MultipartFile quiz = uploadQuizzes.get(i);
						                                                           
						                                                           return CompletableFuture.supplyAsync(() -> {
							                                                           try {
								                                                           return createCourse(dto, video, quiz);
							                                                           } catch (Exception ex) {
								                                                           log.error("Failed to create course '{}': {}", dto.title(), ex.getMessage());
								                                                           throw new BadRequestException(
										                                                           "Failed to create course '" + dto.title() + "': " + ex.getMessage()
								                                                           );
							                                                           }
						                                                           }, fileUploadExecutor);
					                                                           })
					                                                           .toList();
			
			List<CreateCourseResponseDto> results = futures.stream()
					                                        .map(future -> {
						                                        try {
							                                        return future.join();
						                                        } catch (Exception e) {
							                                        Throwable cause = e.getCause() != null ? e.getCause() : e;
							                                        throw new BadRequestException("Bulk course creation failed: " + cause.getMessage());
						                                        }
					                                        })
					                                        .toList();
			
			log.info("Bulk course creation completed. {} courses created", results.size());
			return results;
		}
		
		@Transactional(readOnly = true)
		/**
		 * Every course for staff; only public ones for everyone else.
		 *
		 * <p>The endpoint is permitAll so the catalogue can be browsed before signing
		 * in, and this returned a bare findAll() -- so every PRIVATE course, with its
		 * full module content, was readable by anyone who called it. Visibility is
		 * the field self-enrolment is gated on, so it has to mean something here too.
		 */
		public List<CreateCourseResponseDto> fetchAllCourses() {
			boolean staff = currentUserIsStaff();
			log.info("Fetching {} courses", staff ? "all" : "public");

			return courseRepository.findAll()
					       .stream()
					       .filter(course -> staff || course.getVisibility() == ContentVisibilityType.PUBLIC)
					       .map(courseMapper::toResponseDto)
					        .map(this::resolveMediaUrls)
							.toList();
		}

		/** Staff see the whole catalogue; learners and anonymous callers do not. */
		private boolean currentUserIsStaff() {
			var authentication = org.springframework.security.core.context.SecurityContextHolder
					.getContext().getAuthentication();
			if (authentication == null || !authentication.isAuthenticated()) {
				return false;
			}

			return authentication.getAuthorities().stream()
					.map(Object::toString)
					.anyMatch(role -> role.equals("ROLE_ADMIN")
							|| role.equals("ROLE_SUPER_ADMIN")
							|| role.equals("ROLE_TEACHER")
							|| role.equals("ROLE_PRINCIPAL"));
		}
		

		@Transactional(readOnly = true)
		public CreateCourseResponseDto fetchCourseById(UUID id) {
			log.info("Fetching course with id: {}", id);
			return resolveMediaUrls(courseMapper.toResponseDto(findOrThrow(id)));
		}
		
		@Transactional
		public CreateCourseResponseDto updateCourse(UUID id, UpdateCourseRequestDto dto) {
			log.info("Updating course with id: {}", id);
			Course course = findOrThrow(id);
			
			if (dto.title()             != null) course.setTitle(dto.title());
			if (dto.description()       != null) course.setDescription(dto.description());
			if (dto.category()          != null) course.setCategory(dto.category());
			if (dto.difficulty()        != null) course.setDifficulty(dto.difficulty());
			if (dto.language()          != null) course.setLanguage(dto.language());
			if (dto.estimatedDuration() != null) course.setEstimatedDuration(dto.estimatedDuration());
			if (dto.thumbnail()         != null) course.setThumbnail(dto.thumbnail());
			if (dto.timeRequirement()   != null) course.setTimeRequirement(dto.timeRequirement());
			if (dto.requiredLessons()   != null) course.setRequiredLessons(dto.requiredLessons());
			if (dto.dueDate()           != null) course.setDueDate(dto.dueDate());
			if (dto.completionRule()    != null) course.setCompletionRule(dto.completionRule());
			if (dto.visibility()        != null) course.setVisibility(dto.visibility());
			if (dto.allowDownload() != null
					    && !dto.allowDownload().equals(course.getAllowDownload())) {
				// Opening a course's material to be taken off the platform is a
				// licensing decision, and it was recorded nowhere.
				auditService.record(
						com.scorm.elevate.service.auditService.AuditService.COURSE_DOWNLOAD_CHANGED,
						"COURSE",
						course.getId(),
						course.getTitle(),
						Boolean.TRUE.equals(dto.allowDownload()) ? "Downloads allowed" : "Downloads turned off"
				);
				course.setAllowDownload(dto.allowDownload());
			}

			// When the editor re-sends the module list, fully replace the existing modules so
			// updated media (multiple videos/PDFs), quizzes, and questions are persisted.
			if (dto.modules() != null && !dto.modules().isEmpty()) {
				course.getModules().clear();
				course.getModules().addAll(buildModulesFor(course, dto.modules()));
			}

			boolean hasVideo = dto.uploadVideo() != null && !dto.uploadVideo().isEmpty();
			boolean hasQuiz  = dto.uploadQuiz()  != null && !dto.uploadQuiz().isEmpty();
			
			if (hasVideo && hasQuiz) {
				String oldVideoUrl = course.getUploadVideo();
				String oldQuizUrl  = course.getUploadQuiz();
				
				CompletableFuture<String> videoFuture = CompletableFuture.supplyAsync(
						() -> {
							minioConfig.deleteByKey(oldVideoUrl);
							localStorageService.delete(oldVideoUrl);
							localStorageService.saveVideoOrAudio(dto.uploadVideo(), "courses/videos");
							return minioConfig.uploadVideo(
									dto.uploadVideo(), "courses/videos", "video_" + id
							);
						}, fileUploadExecutor
				);
				
				CompletableFuture<String> quizFuture = CompletableFuture.supplyAsync(
						() -> {
							minioConfig.deleteByUrl(oldQuizUrl);
							localStorageService.delete(oldQuizUrl);
							localStorageService.saveDocument(dto.uploadQuiz(), "courses/quizzes");
							return minioConfig.uploadDocument(
									dto.uploadQuiz(), "courses/quizzes", "quiz_" + id
							);
						}, fileUploadExecutor
				);
				
				CompletableFuture.allOf(videoFuture, quizFuture).join();
				course.setUploadVideo(videoFuture.join());
				course.setUploadQuiz(quizFuture.join());
				
			} else {
				if (hasVideo) {
					minioConfig.deleteByKey(course.getUploadVideo());
					localStorageService.delete(course.getUploadVideo());
					localStorageService.saveVideoOrAudio(dto.uploadVideo(), "courses/videos");
					course.setUploadVideo(minioConfig.uploadVideo(
							dto.uploadVideo(), "courses/videos", "video_" + id
					));
				}
				if (hasQuiz) {
					minioConfig.deleteByKey(course.getUploadQuiz());
					localStorageService.delete(course.getUploadQuiz());
					localStorageService.saveDocument(dto.uploadQuiz(), "courses/quizzes");
					course.setUploadQuiz(minioConfig.uploadDocument(
							dto.uploadQuiz(), "courses/quizzes", "quiz_" + id
					));
				}
			}
			
			Course updated = courseRepository.save(course);
			log.info("Course updated — id: {}", updated.getId());

			return resolveMediaUrls(courseMapper.toResponseDto(updated));
		}
		
		// ─────────────────────────────────────────────
		// 6. DELETE
		// ─────────────────────────────────────────────
		/**
		 * Deletes a course and everything stored with it.
		 *
		 * <p>Nothing stood between an administrator and this. A course with fifty
		 * learners part-way through it deleted exactly as quietly as an empty
		 * draft, taking every enrolment and every record of progress with it, and
		 * the only way to find out that had happened was for the learners to
		 * report that a course had vanished.
		 *
		 * <p>Refused while anyone is enrolled unless the caller says explicitly
		 * that they mean it. The count is in the message, because "23 learners are
		 * enrolled" is the fact that changes the decision.
		 */
		@Transactional
		public void deleteCourse(UUID id, boolean force) {
			log.info("Deleting course with id: {}", id);
			Course course = findOrThrow(id);

			long enrolled = courseAssignmentRepository.findByCourseIdOrderByCreatedAtDesc(id).stream()
					                .filter(assignment -> !Boolean.TRUE.equals(assignment.getAccessRevoked()))
					                .count();

			if (enrolled > 0 && !force) {
				throw new BadRequestException(
						enrolled + " learner(s) are enrolled on this course. Deleting it removes their enrolment "
								+ "and everything they have done on it. Confirm to continue."
				);
			}

			auditService.record(
					com.scorm.elevate.service.auditService.AuditService.COURSE_DELETED,
					"COURSE",
					id,
					course.getTitle(),
					enrolled + " enrolment(s) removed with it"
			);
			
			String videoCloudUrl  = course.getUploadVideo();
			String quizCloudUrl   = course.getUploadQuiz();
			String videoLocalPath = course.getUploadVideoLocal();
			String quizLocalPath  = course.getUploadQuizLocal();
			
			CompletableFuture<Void> deleteVideo = CompletableFuture.runAsync(
					() -> {
						minioConfig.deleteByKey(videoCloudUrl);
						localStorageService.delete(videoLocalPath);
					}, fileUploadExecutor
			);
			
			CompletableFuture<Void> deleteQuiz = CompletableFuture.runAsync(
					() -> {
						minioConfig.deleteByKey(quizCloudUrl);
						localStorageService.delete(quizLocalPath);
					}, fileUploadExecutor
			);
			
			CompletableFuture.allOf(deleteVideo, deleteQuiz).join();
			
			courseRepository.delete(course);
			log.info("Course deleted — id: {}", id);
		}
		
		@Transactional
		public CreateCourseResponseDto deleteUploadPackage(UUID id, String packageType) {
			log.info("Deleting {} package for course id: {}", packageType, id);
			Course course = findOrThrow(id);
			
			switch (packageType.toLowerCase()) {
				case "video" -> {
					if (course.getUploadVideo() == null)
						throw new BadRequestException("No video package found for this course");
					
					String videoUrl = course.getUploadVideo();
					CompletableFuture.allOf(
							CompletableFuture.runAsync(
									() -> minioConfig.deleteByKey(videoUrl), fileUploadExecutor),
							CompletableFuture.runAsync(
									() -> localStorageService.delete(videoUrl), fileUploadExecutor)
					).join();
					
					course.setUploadVideo(null);
				}
				case "quiz" -> {
					if (course.getUploadQuiz() == null)
						throw new BadRequestException("No quiz package found for this course");
					
					String quizUrl = course.getUploadQuiz();
					CompletableFuture.allOf(
							CompletableFuture.runAsync(
									() -> minioConfig.deleteByKey(quizUrl), fileUploadExecutor),
							CompletableFuture.runAsync(
									() -> localStorageService.delete(quizUrl), fileUploadExecutor)
					).join();
					
					course.setUploadQuiz(null);
				}
				default -> throw new BadRequestException("Invalid package type. Use 'video' or 'quiz'");
			}

			return resolveMediaUrls(courseMapper.toResponseDto(courseRepository.save(course)));
		}
		
		@Transactional(readOnly = true)
		public CoursePageResponseDto searchCourses(CourseSearchRequestDto req) {
			log.info("Searching courses with keyword: {}", req.keyword());
			
			Sort sort = req.sortDir().equalsIgnoreCase("asc")
					            ? Sort.by(req.sortBy()).ascending()
					            : Sort.by(req.sortBy()).descending();
			
			Pageable pageable = PageRequest.of(req.page(), req.size(), sort);
			
			Page<Course> page = courseRepository.findAll(
					CourseSpecification.withFilters(req.keyword(), req.category(), req.language(), req.visibility()),
					pageable
			);
			
			return new CoursePageResponseDto(
					page.getContent().stream()
							.map(courseMapper::toResponseDto)
							.map(this::resolveMediaUrls)
							.toList(),
					page.getNumber(),
					page.getTotalPages(),
					page.getTotalElements(),
					page.getSize()
			);
		}
		

		@Transactional(readOnly = true)
		public long countCourses() {
			log.info("Counting courses");
			return courseRepository.count();
		}
		
		
		/**
		 * Publishes or unpublishes a course.
		 *
		 * <p>Visibility decides whether learners can find a course in Explore and
		 * enrol themselves, so it is the publish switch -- but it could only be
		 * changed by resubmitting the entire course as multipart form data, which is
		 * why there was no way to take one back down.
		 *
		 * <p>Publishing an empty course is refused: a learner who enrols in one has
		 * nothing to open and no way to tell that from a fault.
		 */
		@Transactional
		public CreateCourseResponseDto changeVisibility(UUID id, ContentVisibilityType visibility) {
			Course course = findOrThrow(id);

			if (visibility == ContentVisibilityType.PUBLIC
					    && (course.getModules() == null || course.getModules().isEmpty())) {
				throw new BadRequestException(
						"This course has no modules yet, so there would be nothing for a learner to open."
				);
			}

			if (course.getVisibility() == visibility) {
				return resolveMediaUrls(courseMapper.toResponseDto(course));
			}

			course.setVisibility(visibility);
			Course saved = courseRepository.save(course);

			log.info("Course {} is now {}", id, visibility);
			return resolveMediaUrls(courseMapper.toResponseDto(saved));
		}

		/**
		 * Copies a course, its modules, lessons, quizzes and questions.
		 *
		 * <p>Courses in a series differ by a few lessons and share their structure,
		 * completion rules and scoring. Rebuilding that by hand for each one is the
		 * slowest thing in course authoring, and the copy is where mistakes creep in.
		 *
		 * <p>The copy arrives private, so it cannot reach learners before its author
		 * has looked at it.
		 */
		@Transactional
		public CreateCourseResponseDto duplicateCourse(UUID id) {
			Course source = findOrThrow(id);

			Course copy = new Course();
			copy.setTitle(nextCopyTitle(source.getTitle()));
			copy.setDescription(source.getDescription());
			copy.setCategory(source.getCategory());
			copy.setDifficulty(source.getDifficulty());
			copy.setLanguage(source.getLanguage());
			copy.setEstimatedDuration(source.getEstimatedDuration());
			copy.setThumbnail(source.getThumbnail());
			copy.setTimeRequirement(source.getTimeRequirement());
			copy.setRequiredLessons(source.getRequiredLessons());
			copy.setCompletionRule(source.getCompletionRule());
			copy.setPrice(source.getPrice());
			copy.setTeacher(source.getTeacher());
			copy.setUploadVideo(source.getUploadVideo());
			copy.setUploadQuiz(source.getUploadQuiz());
			copy.setUploadVideoLocal(source.getUploadVideoLocal());
			copy.setUploadQuizLocal(source.getUploadQuizLocal());

			// Never inherited: a copy that arrived public would put an unreviewed
			// course in front of learners the moment it was created.
			copy.setVisibility(ContentVisibilityType.PRIVATE);
			// Nor this, for the same reason: whether material may leave the platform
			// is a decision about the course that was reviewed, not its copy.
			copy.setAllowDownload(Boolean.FALSE);
			// A due date belongs to the run of a course, not to its shape.
			copy.setDueDate(null);

			List<Module> modules = new ArrayList<>();
			if (source.getModules() != null) {
				for (Module sourceModule : source.getModules()) {
					modules.add(copyModule(sourceModule, copy));
				}
			}
			copy.setModules(modules);

			Course saved = courseRepository.save(copy);
			log.info("Duplicated course {} into {} ({} modules)", id, saved.getId(), modules.size());
			return resolveMediaUrls(courseMapper.toResponseDto(saved));
		}

		private Module copyModule(Module source, Course owner) {
			Module module = new Module();
			module.setCourse(owner);
			module.setTitle(source.getTitle());
			module.setDescription(source.getDescription());
			module.setContentUrl(source.getContentUrl());
			module.setUploadVideo(source.getUploadVideo());
			module.setMediaItemsJson(source.getMediaItemsJson());

			List<com.scorm.elevate.entity.courseLesson.CourseLesson> lessons = new ArrayList<>();
			if (source.getLessons() != null) {
				for (var sourceLesson : source.getLessons()) {
					var lesson = new com.scorm.elevate.entity.courseLesson.CourseLesson();
					lesson.setModule(module);
					lesson.setTitle(sourceLesson.getTitle());
					lesson.setSummary(sourceLesson.getSummary());
					lesson.setContentHtml(sourceLesson.getContentHtml());
					lesson.setMediaUrl(sourceLesson.getMediaUrl());
					lesson.setMediaType(sourceLesson.getMediaType());
					lesson.setCaptionsUrl(sourceLesson.getCaptionsUrl());
					lesson.setDurationMinutes(sourceLesson.getDurationMinutes());
					lesson.setOrderIndex(sourceLesson.getOrderIndex());

					List<com.scorm.elevate.entity.courseLesson.CourseLessonBlock> blocks = new ArrayList<>();
					if (sourceLesson.getBlocks() != null) {
						for (var sourceBlock : sourceLesson.getBlocks()) {
							var block = new com.scorm.elevate.entity.courseLesson.CourseLessonBlock();
							block.setLesson(lesson);
							block.setBlockType(sourceBlock.getBlockType());
							block.setTitle(sourceBlock.getTitle());
							block.setContentHtml(sourceBlock.getContentHtml());
							block.setAssetUrl(sourceBlock.getAssetUrl());
							block.setOrderIndex(sourceBlock.getOrderIndex());
							blocks.add(block);
						}
					}
					lesson.setBlocks(blocks);
					lessons.add(lesson);
				}
			}
			module.setLessons(lessons);

			List<Quiz> quizzes = new ArrayList<>();
			if (source.getQuizzes() != null) {
				for (Quiz sourceQuiz : source.getQuizzes()) {
					Quiz quiz = new Quiz();
					quiz.setModule(module);
					quiz.setTitle(sourceQuiz.getTitle());
					quiz.setDescription(sourceQuiz.getDescription());
					quiz.setPassingScore(sourceQuiz.getPassingScore());
					quiz.setTimeLimitMinutes(sourceQuiz.getTimeLimitMinutes());
					quizzes.add(quiz);
				}
			}
			module.setQuizzes(quizzes);

			List<Question> questions = new ArrayList<>();
			if (source.getQuestions() != null) {
				for (Question sourceQuestion : source.getQuestions()) {
					Question question = new Question();
					question.setModule(module);
					question.setQuestionText(sourceQuestion.getQuestionText());
					question.setAnswerOptions(new ArrayList<>(sourceQuestion.getAnswerOptions()));
					question.setCorrectAnswer(sourceQuestion.getCorrectAnswer());
					questions.add(question);
				}
			}
			module.setQuestions(questions);

			return module;
		}

		/** "Onboarding" becomes "Copy of Onboarding", then "Copy of Onboarding (2)". */
		private String nextCopyTitle(String title) {
			String base = (title == null || title.isBlank()) ? "Untitled course" : title.trim();
			String candidate = base.startsWith("Copy of ") ? base : "Copy of " + base;

			int suffix = 2;
			String unique = candidate;
			while (courseRepository.existsByTitleIgnoreCase(unique)) {
				unique = candidate + " (" + suffix++ + ")";
			}
			return unique;
		}

		private Course findOrThrow(UUID id) {
			return courseRepository.findById(id)
					       .orElseThrow(() -> new NotFoundException(
							       "Course not found with id: " + id
					       ));
		}
		
		private User resolveCourseOwner(UUID ownerId) {
			User owner = userRepository.findById(ownerId)
					               .orElseThrow(() -> new NotFoundException(
							               "User not found with id: " + ownerId
					               ));
			if (owner.getRole() != UserRole.TEACHER
					&& owner.getRole() != UserRole.ADMIN
					&& owner.getRole() != UserRole.SUPER_ADMIN) {
				throw new BadRequestException("User is not allowed to own a course");
			}
			return owner;
		}

		private static final com.fasterxml.jackson.databind.ObjectMapper MEDIA_MAPPER =
				new com.fasterxml.jackson.databind.ObjectMapper();

		/** Builds fully-wired Module entities (media JSON + quizzes + questions) for a course. */
		private List<Module> buildModulesFor(Course course, List<com.scorm.elevate.dtos.module.CreateModuleRequestDto> moduleDtos) {
			return moduleDtos.stream().map(moduleDto -> {
				Module module = moduleMapper.toEntity(moduleDto);
				module.setCourse(course);
				module.setMediaItemsJson(serializeMediaItems(moduleDto.mediaItems()));

				if (moduleDto.quizzes() != null && !moduleDto.quizzes().isEmpty()) {
					List<Quiz> quizzes = moduleDto.quizzes().stream().map(quizDto -> {
						Quiz quiz = quizMapper.toEntity(quizDto);
						quiz.setModule(module);
						return quiz;
					}).collect(Collectors.toList());
					module.setQuizzes(quizzes);
				}

				if (moduleDto.questions() != null && !moduleDto.questions().isEmpty()) {
					List<Question> questions = moduleDto.questions().stream().map(questionDto -> {
						Question question = questionMapper.toEntity(questionDto);
						question.setModule(module);
						return question;
					}).collect(Collectors.toList());
					module.setQuestions(questions);
				}

				module.setLessons(buildLessonsFor(module, moduleDto.lessons()));

				return module;
			}).collect(Collectors.toList());
		}

		/**
		 * Builds the lessons for a module, preserving the order they were authored in.
		 *
		 * <p>The order index is assigned here rather than trusted from the client, so
		 * a missing or duplicated index cannot scramble a learner's path through the
		 * course.
		 */
		private List<com.scorm.elevate.entity.courseLesson.CourseLesson> buildLessonsFor(
				Module module,
				List<com.scorm.elevate.dtos.courseLesson.CourseLessonDto> lessonDtos
		) {
			List<com.scorm.elevate.entity.courseLesson.CourseLesson> lessons = new java.util.ArrayList<>();
			if (lessonDtos == null || lessonDtos.isEmpty()) {
				return lessons;
			}

			for (int i = 0; i < lessonDtos.size(); i++) {
				com.scorm.elevate.dtos.courseLesson.CourseLessonDto dto = lessonDtos.get(i);
				if (dto == null || dto.title() == null || dto.title().isBlank()) {
					continue;
				}

				com.scorm.elevate.entity.courseLesson.CourseLesson lesson =
						com.scorm.elevate.entity.courseLesson.CourseLesson.builder()
								.module(module)
								.title(dto.title())
								.summary(dto.summary())
								.contentHtml(dto.contentHtml())
								.mediaUrl(dto.mediaUrl())
								.mediaType(dto.mediaType())
								.captionsUrl(dto.captionsUrl())
								.durationMinutes(dto.durationMinutes())
								.orderIndex(i)
								.build();

				if (dto.blocks() != null) {
					List<com.scorm.elevate.entity.courseLesson.CourseLessonBlock> blocks = new java.util.ArrayList<>();
					for (int b = 0; b < dto.blocks().size(); b++) {
						com.scorm.elevate.dtos.courseLesson.CourseLessonBlockDto blockDto = dto.blocks().get(b);
						if (blockDto == null || blockDto.blockType() == null || blockDto.blockType().isBlank()) {
							continue;
						}
						blocks.add(com.scorm.elevate.entity.courseLesson.CourseLessonBlock.builder()
								.lesson(lesson)
								.blockType(blockDto.blockType())
								.title(blockDto.title())
								.contentHtml(blockDto.contentHtml())
								.assetUrl(blockDto.assetUrl())
								.orderIndex(b)
								.build());
					}
					lesson.setBlocks(blocks);
				}

				lessons.add(lesson);
			}
			return lessons;
		}

		private String serializeMediaItems(java.util.List<com.scorm.elevate.dtos.module.ModuleMediaItemDto> items) {
			if (items == null || items.isEmpty()) {
				return null;
			}
			try {
				return MEDIA_MAPPER.writeValueAsString(items);
			} catch (Exception e) {
				return null;
			}
		}

		private CreateCourseResponseDto resolveMediaUrls(CreateCourseResponseDto dto) {
			String videoUrl = (dto.uploadVideo() != null && !dto.uploadVideo().isBlank())
					? minioConfig.getVideoPresignedUrl(dto.uploadVideo())
					: null;

			String quizUrl = (dto.uploadQuiz() != null && !dto.uploadQuiz().isBlank())
					? minioConfig.getDocumentPresignedUrl(dto.uploadQuiz())
					: null;

			return new CreateCourseResponseDto(
					dto.id(),
					dto.title(),
					dto.description(),
					dto.category(),
					dto.difficulty(),
					dto.language(),
					dto.estimatedDuration(),
					dto.thumbnail(),
					dto.timeRequirement(),
					dto.requiredLessons(),
					dto.dueDate(),
					dto.completionRule(),
					dto.visibility(),
					dto.allowDownload(),
					videoUrl,
					quizUrl,
					dto.price(),
					dto.teacherId(),
					dto.teacherName(),
					resolveModuleMedia(dto.modules()),
					dto.createdAt(),
					dto.updatedAt()
			);
		}

		/** Re-signs every module's media (contentUrl, uploadVideo, media list) into fresh presigned URLs. */
		private java.util.List<com.scorm.elevate.dtos.module.CreateModuleResponseDto> resolveModuleMedia(
				java.util.List<com.scorm.elevate.dtos.module.CreateModuleResponseDto> modules) {
			if (modules == null || modules.isEmpty()) {
				return modules;
			}
			return modules.stream().map(m -> new com.scorm.elevate.dtos.module.CreateModuleResponseDto(
					m.id(),
					m.title(),
					m.description(),
					resignMediaUrl(m.contentUrl(), false),
					resignMediaUrl(m.uploadVideo(), true),
					resignMediaItemsJson(m.mediaItemsJson()),
					resignLessonMedia(m.lessons()),
					m.quizzes(),
					m.questions(),
					m.createdAt(),
					m.updatedAt()
			)).collect(Collectors.toList());
		}

		/** A lesson's media is stored the same way a module's is, so it expires the same way. */
		private java.util.List<com.scorm.elevate.dtos.courseLesson.CourseLessonDto> resignLessonMedia(
				java.util.List<com.scorm.elevate.dtos.courseLesson.CourseLessonDto> lessons
		) {
			if (lessons == null || lessons.isEmpty()) {
				return lessons;
			}

			return lessons.stream().map(lesson -> new com.scorm.elevate.dtos.courseLesson.CourseLessonDto(
					lesson.id(),
					lesson.title(),
					lesson.summary(),
					lesson.contentHtml(),
					resignMediaUrl(lesson.mediaUrl(), true),
					lesson.mediaType(),
					// Signed like the video it belongs to: a caption file stored in the
					// same private bucket is unreadable without one.
					resignMediaUrl(lesson.captionsUrl(), false),
					lesson.durationMinutes(),
					lesson.orderIndex(),
					lesson.blocks() == null ? null : lesson.blocks().stream()
							.map(block -> new com.scorm.elevate.dtos.courseLesson.CourseLessonBlockDto(
									block.id(),
									block.blockType(),
									block.title(),
									block.contentHtml(),
									resignMediaUrl(block.assetUrl(), false),
									block.orderIndex()
							)).collect(Collectors.toList())
			)).collect(Collectors.toList());
		}

		/** Turns a stored media value (expired presigned URL or key) into a fresh presigned URL. */
		private String resignMediaUrl(String stored, boolean video) {
			if (stored == null || stored.isBlank()) {
				return stored;
			}
			try {
				String key = minioConfig.extractObjectKey(stored);
				if (key == null || key.isBlank()) {
					// Not a bucket URL — it may already be a bare object key. Use it directly
					// unless it's some other absolute URL we can't resolve.
					boolean isUrl = stored.startsWith("http://") || stored.startsWith("https://");
					if (isUrl) {
						return stored;
					}
					key = stored.startsWith("/") ? stored.substring(1) : stored;
				}
				String lower = key.toLowerCase();
				boolean isVideo = video || lower.contains("/videos/")
						|| lower.endsWith(".mp4") || lower.endsWith(".webm")
						|| lower.endsWith(".mov") || lower.endsWith(".m4v");
				return isVideo ? minioConfig.getVideoPresignedUrl(key) : minioConfig.getDocumentPresignedUrl(key);
			} catch (Exception e) {
				log.warn("Could not re-sign module media '{}': {}", stored, e.getMessage());
				return stored;
			}
		}

		/** Re-signs each URL inside a module's media-items JSON array. */
		private String resignMediaItemsJson(String mediaItemsJson) {
			if (mediaItemsJson == null || mediaItemsJson.isBlank()) {
				return mediaItemsJson;
			}
			try {
				java.util.List<com.scorm.elevate.dtos.module.ModuleMediaItemDto> items = MEDIA_MAPPER.readValue(
						mediaItemsJson,
						MEDIA_MAPPER.getTypeFactory().constructCollectionType(
								java.util.List.class, com.scorm.elevate.dtos.module.ModuleMediaItemDto.class));
				java.util.List<com.scorm.elevate.dtos.module.ModuleMediaItemDto> resigned = items.stream()
						.map(it -> new com.scorm.elevate.dtos.module.ModuleMediaItemDto(
								it.type(),
								resignMediaUrl(it.url(), "Video".equalsIgnoreCase(it.type())),
								it.title()))
						.collect(Collectors.toList());
				return MEDIA_MAPPER.writeValueAsString(resigned);
			} catch (Exception e) {
				log.warn("Could not re-sign module media list: {}", e.getMessage());
				return mediaItemsJson;
			}
		}
}
