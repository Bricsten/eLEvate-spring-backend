package com.scorm.elevate.service.scormDraftService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.scormDraft.*;
import com.scorm.elevate.entity.scormAsset.ScormAsset;
import com.scorm.elevate.entity.scormBlock.ScormBlock;
import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.entity.scormLesson.ScormLesson;
import com.scorm.elevate.entity.scormQuiz.ScormQuiz;
import com.scorm.elevate.entity.scormQuizAnswer.ScormQuizAnswer;
import com.scorm.elevate.entity.scormQuizQuestion.ScormQuizQuestion;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.scormDraftRepository.ScormPackageDraftRepository;
import com.scorm.elevate.repository.scormLessonRepository.ScormLessonRepository;
import com.scorm.elevate.repository.scormQuizAnswerRepository.ScormQuizAnswerRepository;
import com.scorm.elevate.repository.scormQuizQuestionRepository.ScormQuizQuestionRepository;
import com.scorm.elevate.repository.scormQuizRepository.ScormQuizRepository;
import com.scorm.elevate.enums.ScormVersionType;
import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.utils.scormPortableRuntime.ScormPortableRuntime;
import com.scorm.elevate.utils.xapiTrackerScriptBuilder.XapiTrackerScriptBuilder;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class ScormDraftService {

	private final ScormPackageDraftRepository draftRepository;
	private final com.scorm.elevate.service.platformSettingService.PlatformSettingService platformSettingService;
	private final ObjectMapper objectMapper;
	private final ScormPortableRuntime scormPortableRuntime;
	private final MinioConfig minioConfig;
	private final XapiTrackerScriptBuilder xapiTrackerScriptBuilder;

	@Transactional
	public ScormDraftResponseDto createDraft(CreateScormDraftRequestDto request) {
		ScormPackageDraft draft = new ScormPackageDraft();
		applyMetadata(draft, request.title(), request.description(), request.packageVersion(), request.scormVersion(),
				request.category(), request.difficulty(), request.estimatedDuration(), request.tags(),
				request.authorName(), request.organization(), request.language(), request.keywords(),
				request.thumbnail(), request.passingScore(), request.maxAttempts(), request.completionRule(),
				request.allowReview(), request.trackTime(), null, null, null);

		draft = draftRepository.save(draft);
		return toResponse(loadDraftGraph(draft.getId()));
	}

	@Transactional(readOnly = true)
	public ScormDraftResponseDto getDraft(UUID id) {
		return toResponse(loadDraftGraph(id));
	}

	@Transactional(readOnly = true)
	public List<ScormDraftResponseDto> listDrafts() {
		// Only in-progress drafts are resumable; drafts already published into a SCORM
		// package are marked PUBLISHED (see markPublished) and excluded here.
		return draftRepository.findByStatusOrderByUpdatedAtDesc(ScormStatus.DRAFT)
				.stream()
				.map(draft -> toResponse(loadDraftGraph(draft.getId())))
				.toList();
	}

	/**
	 * Flags a draft as PUBLISHED once it has been exported into a real SCORM package,
	 * so it drops out of the "continue authoring" list while remaining retrievable by id
	 * for the published package's detail view.
	 */
	@Transactional
	public void markPublished(UUID draftId) {
		if (draftId == null) {
			return;
		}
		draftRepository.findById(draftId).ifPresent(draft -> {
			draft.setStatus(ScormStatus.PUBLISHED);
			draftRepository.save(draft);
		});
	}

	@Transactional
	public ScormDraftResponseDto updateDraft(UUID id, UpdateScormDraftRequestDto request) {
		ScormPackageDraft draft = loadDraftGraph(id);
		applyMetadata(draft, request.title(), request.description(), request.packageVersion(), request.scormVersion(),
				request.category(), request.difficulty(), request.estimatedDuration(), request.tags(),
				request.authorName(), request.organization(), request.language(), request.keywords(),
				request.thumbnail(), request.passingScore(), request.maxAttempts(), request.completionRule(),
				request.allowReview(), request.trackTime(), request.status(), request.sourceType(), request.launchFile());

		draftRepository.save(draft);
		return toResponse(loadDraftGraph(id));
	}

	@Transactional
	public ScormDraftResponseDto replaceStructure(UUID id, ScormDraftStructureRequestDto request) {
		ScormPackageDraft draft = loadDraftGraph(id);
		draft.getLessons().clear();
		draft.getQuizzes().clear();
		draft.getAssets().clear();

		if (request.lessons() != null) {
			for (ScormDraftLessonRequestDto lessonRequest : request.lessons()) {
				ScormLesson lesson = buildLesson(draft, lessonRequest);
				draft.getLessons().add(lesson);
			}
		}

		if (request.quizzes() != null) {
			for (ScormDraftQuizRequestDto quizRequest : request.quizzes()) {
				ScormQuiz quiz = buildQuiz(draft, quizRequest);
				draft.getQuizzes().add(quiz);
			}
		}

		if (request.assets() != null) {
			for (ScormDraftAssetRequestDto assetRequest : request.assets()) {
				ScormAsset asset = buildAsset(draft, assetRequest);
				draft.getAssets().add(asset);
			}
		}

		draftRepository.save(draft);
		return toResponse(loadDraftGraph(id));
	}

	@Transactional(readOnly = true)
	public ScormDraftResponseDto getStructure(UUID id) {
		return toResponse(loadDraftGraph(id));
	}

	public ScormAssetUploadResponseDto uploadAsset(MultipartFile file) {
		if (file == null || file.isEmpty()) {
			throw new BadRequestException("Asset file cannot be empty");
		}

		String url = minioConfig.uploadScormAsset(file, "scorm-content/assets", "scorm_asset");
		return new ScormAssetUploadResponseDto(
				url,
				file.getOriginalFilename() != null ? file.getOriginalFilename() : "asset",
				file.getContentType() != null ? file.getContentType() : "application/octet-stream",
				file.getSize()
		);
	}

	@Transactional(readOnly = true)
	public byte[] exportDraft(UUID id) {
		return exportDraft(id, null, null);
	}

	@Transactional(readOnly = true)
	public byte[] exportDraft(UUID id, ScormRegistration registration, String courseTitle) {
		ScormPackageDraft draft = loadDraftGraph(id);
		ScormDraftResponseDto snapshot = toResponse(draft);
		ScormVersionType scormVersion = snapshot.scormVersion() != null ? snapshot.scormVersion() : ScormVersionType.SCORM_12;
		String resolvedTitle = courseTitle != null && !courseTitle.isBlank()
				? courseTitle
				: snapshot.title();

		try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
		     ZipOutputStream zos = new ZipOutputStream(baos)) {
			List<String> packageFiles = new ArrayList<>();
			packageFiles.add("content/index.html");
			packageFiles.add("content/styles.css");
			packageFiles.add("content/scorm_api.js");
			packageFiles.add("content/course.json");

			addTextEntry(zos, "content/styles.css", scormPortableRuntime.buildStyles());
			addTextEntry(zos, "content/scorm_api.js", scormPortableRuntime.buildApiJs(scormVersion));
			addTextEntry(zos, "content/index.html", buildIndexHtml(snapshot, registration != null));
			addTextEntry(zos, "content/course.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(snapshot));

			if (registration != null) {
				packageFiles.add("content/xapi-tracker.js");
				String trackerScript = xapiTrackerScriptBuilder.build(
						registration.getScormContentId(),
						registration.getVersionNumber(),
						registration.getId(),
						registration.getIngestToken(),
						resolvedTitle
				);
				addTextEntry(zos, "content/xapi-tracker.js", trackerScript);
			}

			for (int i = 0; i < snapshot.lessons().size(); i++) {
				ScormDraftLessonRequestDto lesson = snapshot.lessons().get(i);
				String lessonFile = "content/lessons/lesson-" + (i + 1) + ".html";
				packageFiles.add(lessonFile);
				addTextEntry(zos, lessonFile, buildLessonHtml(lesson, i + 1, snapshot.lessons().size(), snapshot.quizzes().size(), registration != null));
			}

			for (int i = 0; i < snapshot.quizzes().size(); i++) {
				ScormDraftQuizRequestDto quiz = snapshot.quizzes().get(i);
				String quizFile = "content/quizzes/quiz-" + (i + 1) + ".html";
				packageFiles.add(quizFile);
				addTextEntry(zos, quizFile, buildQuizHtml(quiz, i + 1, snapshot, registration != null));
			}

			Map<Integer, String> localAssetPaths = new LinkedHashMap<>();
			if (!snapshot.assets().isEmpty()) {
				for (int i = 0; i < snapshot.assets().size(); i++) {
					ScormDraftAssetRequestDto asset = snapshot.assets().get(i);
					String localPath = embedAssetIfPossible(zos, asset, i + 1);
					if (localPath != null) {
						localAssetPaths.put(i, localPath);
						packageFiles.add(localPath);
					}
				}
				packageFiles.add("content/assets/index.html");
				addTextEntry(zos, "content/assets/index.html", buildAssetsHtml(snapshot, localAssetPaths));
			}

			addTextEntry(zos, "imsmanifest.xml", buildManifestXml(snapshot, packageFiles));

			zos.finish();
			return baos.toByteArray();
		} catch (IOException ex) {
			throw new BadRequestException("Failed to export authored SCORM draft", ex);
		}
	}

	@Transactional
	public void deleteDraft(UUID id) {
		if (!draftRepository.existsById(id)) {
			throw new NotFoundException("SCORM draft not found with id: " + id);
		}

		ScormPackageDraft draft = loadDraftGraph(id);
		draft.getLessons().clear();
		draft.getQuizzes().clear();
		draft.getAssets().clear();
		draftRepository.delete(draft);
	}

	private void applyMetadata(
			ScormPackageDraft draft,
			String title,
			String description,
			Integer packageVersion,
			com.scorm.elevate.enums.ScormVersionType scormVersion,
			String category,
			com.scorm.elevate.enums.DifficultyType difficulty,
			Long estimatedDuration,
			String tags,
			String authorName,
			String organization,
			com.scorm.elevate.enums.LanguageType language,
			String keywords,
			String thumbnail,
			Integer passingScore,
			Integer maxAttempts,
			String completionRule,
			Boolean allowReview,
			Boolean trackTime,
			String status,
			String sourceType,
			String launchFile
	) {
		if (title != null) draft.setTitle(title);
		if (description != null) draft.setDescription(description);
		if (packageVersion != null) draft.setPackageVersion(packageVersion);
		if (scormVersion != null) draft.setScormVersion(scormVersion);
		if (category != null) draft.setCategory(category);
		if (difficulty != null) draft.setDifficulty(difficulty);
		if (estimatedDuration != null) draft.setEstimatedDuration(estimatedDuration);
		if (tags != null) draft.setTags(tags);
		if (tags == null && draft.getTags() == null) draft.setTags("");
		if (authorName != null) draft.setAuthorName(authorName);
		else if (draft.getAuthorName() == null) draft.setAuthorName("eLEvate Author");
		if (organization != null) draft.setOrganization(organization);
		else if (draft.getOrganization() == null) draft.setOrganization("eLEvate");
		if (language != null) draft.setLanguage(language);
		else if (draft.getLanguage() == null) draft.setLanguage(com.scorm.elevate.enums.LanguageType.ENGLISH);
		if (keywords != null) draft.setKeywords(keywords);
		else if (draft.getKeywords() == null) draft.setKeywords("");
		if (thumbnail != null) draft.setThumbnail(thumbnail);
		// A new package with no explicit value takes the organisation's configured
		// defaults, so the settings screen governs what authors start from.
		if (passingScore != null) draft.setPassingScore(passingScore);
		else if (draft.getPassingScore() == null) {
			draft.setPassingScore(platformSettingService.getInt(
					com.scorm.elevate.config.platformSettings.SettingKeys.DEFAULT_PASSING_SCORE, 80));
		}
		if (maxAttempts != null) draft.setMaxAttempts(maxAttempts);
		else if (draft.getMaxAttempts() == null) {
			draft.setMaxAttempts(platformSettingService.getInt(
					com.scorm.elevate.config.platformSettings.SettingKeys.DEFAULT_MAX_ATTEMPTS, 3));
		}
		if (completionRule != null && !completionRule.isBlank()) draft.setCompletionRule(completionRule);
		if (allowReview != null) draft.setAllowReview(allowReview);
		if (trackTime != null) draft.setTrackTime(trackTime);
		if (status != null && !status.isBlank()) draft.setStatus(ScormStatus.valueOf(status.trim().toUpperCase()));
		if (sourceType != null && !sourceType.isBlank()) draft.setSourceType(sourceType.trim());
		if (launchFile != null && !launchFile.isBlank()) draft.setLaunchFile(launchFile.trim());
	}

	private ScormPackageDraft loadDraftGraph(UUID id) {
		ScormPackageDraft draft = draftRepository.findById(id)
				.orElseThrow(() -> new NotFoundException("SCORM draft not found with id: " + id));

		draft.getLessons().size();
		draft.getQuizzes().size();
		draft.getAssets().size();
		draft.getLessons().forEach(lesson -> lesson.getBlocks().size());
		draft.getQuizzes().forEach(quiz -> quiz.getQuestions().size());
		draft.getQuizzes().forEach(quiz -> quiz.getQuestions().forEach(question -> question.getAnswers().size()));
		return draft;
	}

	private ScormLesson buildLesson(ScormPackageDraft draft, ScormDraftLessonRequestDto request) {
		ScormLesson lesson = ScormLesson.builder()
				.draft(draft)
				.title(request.title())
				.summary(request.summary())
				.contentHtml(request.contentHtml())
				.orderIndex(request.orderIndex() != null ? request.orderIndex() : 0)
				.build();

		List<ScormBlock> blocks = new ArrayList<>();
		if (request.blocks() != null) {
			for (ScormDraftBlockRequestDto blockRequest : request.blocks()) {
				ScormBlock block = ScormBlock.builder()
						.lesson(lesson)
						.blockType(blockRequest.blockType())
						.title(blockRequest.title())
						.contentHtml(blockRequest.contentHtml())
						.assetUrl(blockRequest.assetUrl())
						.orderIndex(blockRequest.orderIndex() != null ? blockRequest.orderIndex() : 0)
						.build();
				blocks.add(block);
			}
		}
		lesson.setBlocks(blocks);
		return lesson;
	}

	private ScormQuiz buildQuiz(ScormPackageDraft draft, ScormDraftQuizRequestDto request) {
		ScormQuiz quiz = ScormQuiz.builder()
				.draft(draft)
				.title(request.title())
				.description(request.description())
				.passingScore(request.passingScore() != null ? request.passingScore() : 80)
				.shuffleQuestions(request.shuffleQuestions() != null && request.shuffleQuestions())
				.orderIndex(request.orderIndex() != null ? request.orderIndex() : 0)
				.build();

		List<ScormQuizQuestion> questions = new ArrayList<>();
		if (request.questions() != null) {
			for (ScormDraftQuizQuestionRequestDto questionRequest : request.questions()) {
				ScormQuizQuestion question = ScormQuizQuestion.builder()
						.quiz(quiz)
						.prompt(questionRequest.prompt())
						.questionType(questionRequest.questionType())
						.correctAnswer(questionRequest.correctAnswer())
						.points(questionRequest.points() != null ? questionRequest.points() : 1)
						.orderIndex(questionRequest.orderIndex() != null ? questionRequest.orderIndex() : 0)
						.build();

				List<ScormQuizAnswer> answers = new ArrayList<>();
				if (questionRequest.answers() != null) {
					for (ScormDraftQuizAnswerRequestDto answerRequest : questionRequest.answers()) {
						ScormQuizAnswer answer = ScormQuizAnswer.builder()
								.question(question)
								.answerText(answerRequest.answerText())
								.correct(answerRequest.correct() != null && answerRequest.correct())
								.orderIndex(answerRequest.orderIndex() != null ? answerRequest.orderIndex() : 0)
								.build();
						answers.add(answer);
					}
				}
				question.setAnswers(answers);
				questions.add(question);
			}
		}
		quiz.setQuestions(questions);
		return quiz;
	}

	private ScormAsset buildAsset(ScormPackageDraft draft, ScormDraftAssetRequestDto request) {
		return ScormAsset.builder()
				.draft(draft)
				.assetName(request.assetName())
				.mimeType(request.mimeType())
				.assetUrl(request.assetUrl())
				.assetSizeBytes(request.assetSizeBytes())
				.description(request.description())
				.orderIndex(request.orderIndex() != null ? request.orderIndex() : 0)
				.build();
	}

	private ScormDraftResponseDto toResponse(ScormPackageDraft draft) {
		List<ScormDraftLessonRequestDto> lessons = draft.getLessons().stream()
				.sorted(Comparator.comparingInt(lesson -> lesson.getOrderIndex() != null ? lesson.getOrderIndex() : 0))
				.map(this::toLessonDto)
				.toList();

		List<ScormDraftQuizRequestDto> quizzes = draft.getQuizzes().stream()
				.sorted(Comparator.comparingInt(quiz -> quiz.getOrderIndex() != null ? quiz.getOrderIndex() : 0))
				.map(this::toQuizDto)
				.toList();

		List<ScormDraftAssetRequestDto> assets = draft.getAssets().stream()
				.sorted(Comparator.comparingInt(asset -> asset.getOrderIndex() != null ? asset.getOrderIndex() : 0))
				.map(this::toAssetDto)
				.toList();

		return new ScormDraftResponseDto(
				draft.getId(),
				draft.getTitle(),
				draft.getDescription(),
				draft.getPackageVersion(),
				draft.getScormVersion(),
				draft.getCategory(),
				draft.getDifficulty(),
				draft.getEstimatedDuration(),
				draft.getTags(),
				draft.getAuthorName(),
				draft.getOrganization(),
				draft.getLanguage(),
				draft.getKeywords(),
				draft.getThumbnail(),
				draft.getStatus(),
				draft.getSourceType(),
				draft.getPassingScore(),
				draft.getMaxAttempts(),
				draft.getCompletionRule(),
				draft.getAllowReview(),
				draft.getTrackTime(),
				draft.getLaunchFile(),
				lessons.size(),
				quizzes.size(),
				assets.size(),
				lessons,
				quizzes,
				assets,
				draft.getCreatedAt(),
				draft.getUpdatedAt()
		);
	}

	private ScormDraftLessonRequestDto toLessonDto(ScormLesson lesson) {
		List<ScormDraftBlockRequestDto> blocks = lesson.getBlocks().stream()
				.sorted(Comparator.comparingInt(block -> block.getOrderIndex() != null ? block.getOrderIndex() : 0))
				.map(block -> new ScormDraftBlockRequestDto(
						block.getBlockType(),
						block.getTitle(),
						block.getContentHtml(),
						block.getAssetUrl(),
						block.getOrderIndex()
				))
				.toList();

		return new ScormDraftLessonRequestDto(
				lesson.getTitle(),
				lesson.getSummary(),
				lesson.getContentHtml(),
				lesson.getOrderIndex(),
				blocks
		);
	}

	private ScormDraftQuizRequestDto toQuizDto(ScormQuiz quiz) {
		List<ScormDraftQuizQuestionRequestDto> questions = quiz.getQuestions().stream()
				.sorted(Comparator.comparingInt(question -> question.getOrderIndex() != null ? question.getOrderIndex() : 0))
				.map(question -> {
					List<ScormDraftQuizAnswerRequestDto> answers = question.getAnswers().stream()
							.sorted(Comparator.comparingInt(answer -> answer.getOrderIndex() != null ? answer.getOrderIndex() : 0))
							.map(answer -> new ScormDraftQuizAnswerRequestDto(
									answer.getAnswerText(),
									answer.getCorrect(),
									answer.getOrderIndex()
							))
							.toList();

					return new ScormDraftQuizQuestionRequestDto(
							question.getPrompt(),
							question.getQuestionType(),
							question.getCorrectAnswer(),
							question.getPoints(),
							question.getOrderIndex(),
							answers
					);
				})
				.toList();

		return new ScormDraftQuizRequestDto(
				quiz.getTitle(),
				quiz.getDescription(),
				quiz.getPassingScore(),
				quiz.getShuffleQuestions(),
				quiz.getOrderIndex(),
				questions
		);
	}

	private ScormDraftAssetRequestDto toAssetDto(ScormAsset asset) {
		return new ScormDraftAssetRequestDto(
				asset.getAssetName(),
				asset.getMimeType(),
				asset.getAssetUrl(),
				asset.getAssetSizeBytes(),
				asset.getDescription(),
				asset.getOrderIndex()
		);
	}

	private void addTextEntry(ZipOutputStream zos, String name, String content) throws IOException {
		ZipEntry entry = new ZipEntry(name);
		zos.putNextEntry(entry);
		zos.write(content.getBytes(StandardCharsets.UTF_8));
		zos.closeEntry();
	}

	private String buildManifestXml(ScormDraftResponseDto draft, List<String> packageFiles) {
		String identifier = "ELEVATE_" + draft.id().toString().replace("-", "").toUpperCase();
		String title = escapeXml(draft.title() != null ? draft.title() : "eLEvate Course");
		String description = escapeXml(draft.description() != null ? draft.description() : "");
		String language = draft.language() != null ? draft.language().name().toLowerCase() : "en";
		String version = draft.packageVersion() != null ? String.valueOf(draft.packageVersion()) : "1";
		String author = escapeXml(draft.authorName() != null ? draft.authorName() : "eLEvate Author");
		int masteryScore = draft.passingScore() != null ? draft.passingScore() : 80;
		String launchFile = "content/index.html";
		StringBuilder resourceFiles = new StringBuilder();
		for (String file : packageFiles) {
			resourceFiles.append("""
			                    <file href="%s"/>
			                """.formatted(escapeXml(file)));
		}

		String manifest = """
				<?xml version="1.0" encoding="UTF-8"?>
				<manifest identifier="%s"
				          version="%s"
				          xmlns="http://www.imsproject.org/xsd/imscp_rootv1p1p2"
				          xmlns:adlcp="http://www.adlnet.org/xsd/adlcp_rootv1p2"
				          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
				          xsi:schemaLocation="http://www.imsproject.org/xsd/imscp_rootv1p1p2 imscp_rootv1p1p2.xsd http://www.adlnet.org/xsd/adlcp_rootv1p2 adlcp_rootv1p2.xsd">
				    <metadata>
				        <schema>ADL SCORM</schema>
				        <schemaversion>1.2</schemaversion>
				        <lom xmlns="http://ltsc.ieee.org/xsd/LOM">
				            <general>
				                <title><string language="%s">%s</string></title>
				                <description><string language="%s">%s</string></description>
				                <language>%s</language>
				            </general>
				            <lifecycle>
				                <version><string>%s</string></version>
				                <contribute>
				                    <role><source>LOMv1.0</source><value>Author</value></role>
				                    <entity>%s</entity>
				                </contribute>
				            </lifecycle>
				            <technical>
				                <format>text/html</format>
				            </technical>
				        </lom>
				    </metadata>
				    <organizations default="ORG_%s">
				        <organization identifier="ORG_%s" structure="hierarchical">
				            <title>%s</title>
				            <item identifier="ITEM_LAUNCH" identifierref="RES_LAUNCH">
				                <title>%s</title>
				                <adlcp:masteryscore>%d</adlcp:masteryscore>
				            </item>
				        </organization>
				    </organizations>
				    <resources>
				        <resource identifier="RES_LAUNCH"
				                  type="webcontent"
				                  adlcp:scormtype="sco"
				                  href="content/index.html">
				%s
				        </resource>
				    </resources>
				</manifest>
				""".formatted(
				identifier,
				escapeXml(version),
				language,
				title,
				language,
				description,
				language,
				escapeXml(version),
				author,
				identifier,
				identifier,
				title,
				title,
				masteryScore,
				resourceFiles
		);

		// The base template above is SCORM 1.2. For 2004, swap the content-packaging and
		// ADL namespaces + schema version so SCORM Cloud (and other LMSs) detect it as 2004.
		boolean is2004 = draft.scormVersion() == ScormVersionType.SCORM_2004
				|| draft.scormVersion() == ScormVersionType.SCORM_13;
		if (is2004) {
			manifest = manifest
					.replace("http://www.imsproject.org/xsd/imscp_rootv1p1p2", "http://www.imsglobal.org/xsd/imscp_v1p1")
					.replace("http://www.adlnet.org/xsd/adlcp_rootv1p2", "http://www.adlnet.org/xsd/adlcp_v1p3")
					.replace("imscp_rootv1p1p2.xsd", "imscp_v1p1.xsd")
					.replace("adlcp_rootv1p2.xsd", "adlcp_v1p3.xsd")
					.replace("<schemaversion>1.2</schemaversion>", "<schemaversion>2004 4th Edition</schemaversion>")
					.replace("adlcp:scormtype=", "adlcp:scormType=")
					.replaceAll("\\s*<adlcp:masteryscore>\\d+</adlcp:masteryscore>", "");
		}
		return manifest;
	}

	private String buildIndexHtml(ScormDraftResponseDto draft) {
		return buildIndexHtml(draft, false);
	}

	private String buildIndexHtml(ScormDraftResponseDto draft, boolean includeXapiTracker) {
		StringBuilder lessonsHtml = new StringBuilder();
		for (int i = 0; i < draft.lessons().size(); i++) {
			ScormDraftLessonRequestDto lesson = draft.lessons().get(i);
			lessonsHtml.append("<li><a href=\"lessons/lesson-")
					.append(i + 1)
					.append(".html\" data-track=\"lesson-")
					.append(i + 1)
					.append("\">")
					.append(escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + (i + 1)))
					.append("</a></li>");
		}

		StringBuilder quizzesHtml = new StringBuilder();
		for (int i = 0; i < draft.quizzes().size(); i++) {
			ScormDraftQuizRequestDto quiz = draft.quizzes().get(i);
			quizzesHtml.append("<li><a href=\"quizzes/quiz-")
					.append(i + 1)
					.append(".html\" data-track=\"quiz-")
					.append(i + 1)
					.append("\">")
					.append(escapeHtml(quiz.title() != null ? quiz.title() : "Quiz " + (i + 1)))
					.append("</a></li>");
		}

		String assetsPanel = draft.assets().isEmpty()
				? ""
				: """
				    <div class="panel">
				      <h2>Assets</h2>
				      <ul class="list"><li><a href="assets/index.html" data-track="assets">Open course assets</a></li></ul>
				    </div>
				  """;

		int lessonCount = draft.lessons().size();
		int quizCount = draft.quizzes().size();
		int passingScore = draft.passingScore() != null ? draft.passingScore() : 80;

		return """
				<!doctype html>
				<html lang="en">
				  <head>
				    <meta charset="utf-8" />
				    <meta name="viewport" content="width=device-width, initial-scale=1" />
				    <title>%s</title>
				    <link rel="stylesheet" href="styles.css" />
				    <script src="scorm_api.js"></script>
				    %s
				  </head>
				  <body>
				    <div class="shell">
				      <div class="hero">
				        <h1>%s</h1>
				        <p>%s</p>
				      </div>
				      <div class="panel">
				        <h2>Lessons (%d)</h2>
				        <ul class="list">%s</ul>
				      </div>
				      <div class="panel">
				        <h2>Quizzes (%d)</h2>
				        <ul class="list">%s</ul>
				      </div>
				      %s
				      <div class="actions">
				        <button type="button" id="completeBtn">Mark Course Complete</button>
				        <button type="button" id="exitBtn" class="secondary">Save &amp; Exit</button>
				      </div>
				      <div class="status" id="statusText">Initializing SCORM runtime...</div>
				      <div id="certArea" style="display:none;margin-top:14px;">
				        <a id="certBtn" class="btn" href="#" target="_blank" rel="noopener">&#127891; Claim your certificate</a>
				      </div>
				      <div id="activitiesArea" class="actions" style="display:none;margin-top:14px;">
				        <a id="participateLink" class="btn secondary" href="#" target="_blank" rel="noopener" style="display:none;"></a>
				        <a id="submitLink" class="btn secondary" href="#" target="_blank" rel="noopener" style="display:none;"></a>
				      </div>
				    </div>
				    <script>
				      (function () {
				        var lessonCount = %d;
				        var quizCount = %d;
				        var passingScore = %d;
				        var progress = { lessons: {}, quizzes: {}, score: null };

				        function loadProgress() {
				          try {
				            var raw = SCORM_API.getSuspendData();
				            if (raw) {
				              progress = Object.assign(progress, JSON.parse(raw));
				            }
				          } catch (err) {}
				          var local = SCORM_API.readLocalProgress();
				          if (local) {
				            progress.lessons = Object.assign({}, progress.lessons, local.lessons || {});
				            progress.quizzes = Object.assign({}, progress.quizzes, local.quizzes || {});
				            if (local.score != null) progress.score = local.score;
				            if (local.lastLocation) progress.lastLocation = local.lastLocation;
				          }
				          var location = SCORM_API.getLocation();
				          if (location) {
				            progress.lastLocation = location;
				          }
				        }

				        function saveProgress() {
				          progress.total = lessonCount + quizCount;
				          progress.percent = progress.total > 0 ? Math.min(100, Math.round((lessonsDone() + quizzesPassed()) / progress.total * 100)) : 0;
				          SCORM_API.writeLocalProgress(progress);
				          SCORM_API.setSuspendData(progress);
				          SCORM_API.setLocation(progress.lastLocation || "index");
				          SCORM_API.commit();
				        }

				        function updateStatus(message) {
				          document.getElementById("statusText").textContent = message;
				        }

				        function lessonsDone() {
				          return Object.keys(progress.lessons || {}).length;
				        }

				        function quizzesPassed() {
				          var q = progress.quizzes || {};
				          var n = 0;
				          Object.keys(q).forEach(function (k) {
				            var v = q[k];
				            if (v === true || (v && v.passed)) n++;
				          });
				          return n;
				        }

				        function canComplete() {
				          var lessonsOk = lessonCount === 0 || lessonsDone() >= lessonCount;
				          var quizzesOk = quizCount === 0 || quizzesPassed() >= quizCount;
				          return lessonsOk && quizzesOk;
				        }

				        function refreshCompleteButton() {
				          var btn = document.getElementById("completeBtn");
				          if (!btn) return;
				          var ok = canComplete();
				          btn.disabled = !ok;
				          btn.style.opacity = ok ? "1" : "0.55";
				          btn.style.cursor = ok ? "pointer" : "not-allowed";
				          if (ok) {
				            updateStatus("All lessons opened and the quiz passed. You can now mark the course complete.");
				          } else {
				            var todo = [];
				            if (lessonCount > 0 && lessonsDone() < lessonCount) {
				              todo.push("open all lessons (" + lessonsDone() + "/" + lessonCount + ")");
				            }
				            if (quizCount > 0 && quizzesPassed() < quizCount) {
				              todo.push("pass the quiz");
				            }
				            updateStatus("Before finishing you must: " + todo.join(" and ") + ".");
				          }
				        }

				        document.querySelectorAll("a[data-track]").forEach(function (link) {
				          link.addEventListener("click", function () {
				            var key = link.getAttribute("data-track");
				            progress.lastLocation = key;
				            if (key.indexOf("lesson-") === 0) {
				              progress.lessons[key] = true;
				            }
				            saveProgress();
				          });
				        });

				        document.getElementById("completeBtn").addEventListener("click", function () {
				          if (!canComplete()) {
				            refreshCompleteButton();
				            return;
				          }
				          var score = progress.score != null ? progress.score : 100;
				          SCORM_API.setScore(score, 0, 100);
				          SCORM_API.setStatus(score >= passingScore ? "passed" : "completed");
				          // Commit records completion + score with the LMS. We deliberately DEFER the final
				          // LMSFinish (SCORM_API.terminate) — on hosts like SCORM Cloud, LMSFinish closes the
				          // content window immediately, which would hide the certificate button. We finalize
				          // only after the learner has had a chance to claim, or right away if there's no cert.
				          saveProgress();
				          if (window.__xapiTracker) {
				            window.__xapiTracker.sendCompletion({
				              completion: true,
				              success: score >= passingScore,
				              score: { scaled: score / 100, raw: score, min: 0, max: 100 }
				            });
				            window.__xapiTracker.send(score >= passingScore ? "passed" : "failed", {
				              success: score >= passingScore,
				              score: { scaled: score / 100, raw: score, min: 0, max: 100 }
				            });
				          }
				          var completeBtnEl = document.getElementById("completeBtn");
				          if (completeBtnEl) { completeBtnEl.disabled = true; completeBtnEl.textContent = "Course Completed"; }
				          function _finalizeAttempt() { SCORM_API.terminate(""); }
				          if (window.__elevateCert) {
				            updateStatus("Course complete! Preparing your certificate…");
				            window.__elevateCert.mintClaim(function (claimUrl) {
				              if (claimUrl) {
				                var area = document.getElementById("certArea");
				                var btn = document.getElementById("certBtn");
				                if (btn && area) { btn.setAttribute("href", claimUrl); area.style.display = "block"; }
				                updateStatus("Course complete! Your certificate is ready below — claim it, then close this window.");
				              } else {
				                updateStatus("Marked complete and reported to the LMS. You can close this window.");
				                _finalizeAttempt();
				              }
				            });
				          } else {
				            updateStatus("Marked complete and reported to the LMS. You can close this window.");
				            _finalizeAttempt();
				          }
				        });

				        document.getElementById("exitBtn").addEventListener("click", function () {
				          saveProgress();
				          if (window.__xapiTracker) {
				            window.__xapiTracker.send("suspended");
				          }
				          SCORM_API.terminate("suspend");
				          updateStatus("Progress saved. You can close this window.");
				        });

				        SCORM_API.initialize();
				        loadProgress();
				        saveProgress();
				        if (window.__xapiTracker) {
				          window.__xapiTracker.send("initialized");
				          // Prior progress at open = the learner is resuming an earlier session.
				          if (progress.percent > 0 || Object.keys(progress.lessons || {}).length > 0 || Object.keys(progress.quizzes || {}).length > 0) {
				            window.__xapiTracker.send("resumed");
				          }
				        }
				        refreshCompleteButton();
				        // Reflect the latest quiz score on the LMS dashboard as soon as the learner
				        // returns to the course home, without waiting for "Mark Course Complete".
				        if (progress.score != null) {
				          SCORM_API.setScore(progress.score, 0, 100);
				          SCORM_API.commit();
				        }
				        // Cross-device resume: pull any progress this learner made on another device
				        // (server State API) and re-render once it has merged into local progress.
				        if (SCORM_API.syncFromServer) {
				          SCORM_API.syncFromServer(function () {
				            loadProgress();
				            saveProgress();
				            refreshCompleteButton();
				            if (progress.score != null) {
				              SCORM_API.setScore(progress.score, 0, 100);
				              SCORM_API.commit();
				            }
				          });
				        }
				        // Show participation / submission activity links based on the live package config.
				        if (window.__elevateConfig) {
				          window.__elevateConfig.load(function (cfg) {
				            cfg = cfg || {};
				            var area = document.getElementById("activitiesArea");
				            var shown = false;
				            if (cfg.participationEnabled && window.__elevateActivities) {
				              var pl = document.getElementById("participateLink");
				              pl.textContent = cfg.participationPrompt || "Submit your answer here";
				              pl.setAttribute("href", window.__elevateActivities.participateUrl());
				              pl.style.display = "inline-block";
				              shown = true;
				            }
				            if (cfg.submissionEnabled && cfg.submissionUrl) {
				              var sl = document.getElementById("submitLink");
				              sl.textContent = cfg.submissionLabel || "Submit your document here";
				              sl.setAttribute("href", cfg.submissionUrl);
				              sl.style.display = "inline-block";
				              sl.addEventListener("click", function () {
				                if (window.__xapiTracker) window.__xapiTracker.send("submitted", { activityId: "submission", activityName: cfg.submissionLabel || "Document submission" });
				              });
				              shown = true;
				            }
				            if (shown && area) area.style.display = "flex";
				          });
				        }
				      })();
				    </script>
				  </body>
				</html>
				""".formatted(
				escapeHtml(draft.title()),
				includeXapiTracker ? "<script src=\"xapi-tracker.js\"></script>" : "",
				escapeHtml(draft.title()),
				escapeHtml(draft.description() != null ? draft.description() : ""),
				lessonCount,
				lessonsHtml.length() == 0 ? "<li>No lessons authored yet.</li>" : lessonsHtml,
				quizCount,
				quizzesHtml.length() == 0 ? "<li>No quizzes authored yet.</li>" : quizzesHtml,
				assetsPanel,
				lessonCount,
				quizCount,
				passingScore
		);
	}

	private String buildLessonHtml(
			ScormDraftLessonRequestDto lesson,
			int index,
			int totalLessons,
			int totalQuizzes,
			boolean includeXapiTracker
	) {
		String trackerTag = includeXapiTracker ? "<script src=\"../xapi-tracker.js\"></script>" : "";
		String lessonTitle = escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + index);
		String summaryHtml = renderRichTextHtml(lesson.summary());
		String bodyHtml = renderRichTextHtml(lesson.contentHtml());
		boolean sameBody = hasEquivalentText(summaryHtml, bodyHtml);

		String heroIntroHtml = "";
		String mainContentHtml = "";
		if (!summaryHtml.isBlank() && !sameBody) {
			heroIntroHtml = "<div class=\"hero-copy\">" + summaryHtml + "</div>";
		}
		if (!sameBody && !bodyHtml.isBlank()) {
			mainContentHtml = "<div class=\"panel\"><div>" + bodyHtml + "</div></div>";
		} else if (!summaryHtml.isBlank() || !bodyHtml.isBlank()) {
			mainContentHtml = "<div class=\"panel\"><div>" + (!bodyHtml.isBlank() ? bodyHtml : summaryHtml) + "</div></div>";
		}

		StringBuilder blocksHtml = new StringBuilder();
		if (lesson.blocks() != null) {
			for (ScormDraftBlockRequestDto block : lesson.blocks()) {
				blocksHtml.append("<section class=\"panel\">");
				if (block.title() != null && !block.title().isBlank()) {
					blocksHtml.append("<h2>").append(escapeHtml(block.title())).append("</h2>");
				}
				if (block.contentHtml() != null && !block.contentHtml().isBlank()) {
					blocksHtml.append("<div>").append(renderRichTextHtml(block.contentHtml())).append("</div>");
				}
				if (block.assetUrl() != null && !block.assetUrl().isBlank()) {
					blocksHtml.append("<p><a class=\"btn secondary\" href=\"")
							.append(escapeHtml(block.assetUrl()))
							.append("\" target=\"_blank\" rel=\"noopener noreferrer\">Open asset</a></p>");
				}
				blocksHtml.append("</section>");
			}
		}

		String nextHref;
		if (index < totalLessons) {
			nextHref = "lesson-" + (index + 1) + ".html";
		} else if (totalQuizzes > 0) {
			nextHref = "../quizzes/quiz-1.html";
		} else {
			nextHref = "../index.html";
		}

		return """
				<!doctype html>
				<html lang="en">
				  <head>
				    <meta charset="utf-8" />
				    <meta name="viewport" content="width=device-width, initial-scale=1" />
				    <title>%s</title>
				    <link rel="stylesheet" href="../styles.css" />
				    <script src="../scorm_api.js"></script>
				    %s
				  </head>
				  <body>
				    <div class="shell">
				      <div class="hero">
				        <h1>%s</h1>
				        %s
				      </div>
				      %s
				      %s
				      <div class="actions">
				        <a class="btn secondary" href="../index.html">Course Home</a>
				        <a class="btn" id="nextLink" href="%s">Continue</a>
				      </div>
				      <div class="status" id="statusText"></div>
				    </div>
				    <script>
				      (function () {
				        SCORM_API.initialize();
				        var key = "lesson-%d";
				        var progress = { lessons: {}, quizzes: {} };
				        var local = SCORM_API.readLocalProgress();
				        if (local) progress = Object.assign(progress, local);
				        try {
				          var raw = SCORM_API.getSuspendData();
				          if (raw) {
				            var remote = JSON.parse(raw);
				            progress.lessons = Object.assign({}, remote.lessons || {}, progress.lessons || {});
				            progress.quizzes = Object.assign({}, remote.quizzes || {}, progress.quizzes || {});
				          }
				        } catch (err) {}
				        if (!progress.lessons) progress.lessons = {};
				        progress.lessons[key] = true;
				        progress.lastLocation = key;
				        var _t = progress.total || 0, _pq = 0, _qs = progress.quizzes || {};
				        Object.keys(_qs).forEach(function (k) { var v = _qs[k]; if (v === true || (v && v.passed)) _pq++; });
				        if (_t > 0) progress.percent = Math.min(100, Math.round((Object.keys(progress.lessons || {}).length + _pq) / _t * 100));
				        SCORM_API.writeLocalProgress(progress);
				        SCORM_API.setSuspendData(progress);
				        SCORM_API.setLocation(key);
				        SCORM_API.setStatus("incomplete");
				        SCORM_API.commit();
				        if (window.__xapiTracker) { window.__xapiTracker.send("experienced", { activityId: key, activityName: "%s" }); window.__xapiTracker.send("completed", { completion: true, activityId: key, activityName: "%s" }); }
				        document.getElementById("statusText").textContent = "Lesson progress saved.";
				        // Content interactions (video play, content links) → interacted
				        if (window.__xapiTracker) {
				          var _lessonName = "%s";
				          document.querySelectorAll("video").forEach(function (v, i) {
				            var played = false;
				            v.addEventListener("play", function () {
				              if (played) return; played = true;
				              window.__xapiTracker.send("interacted", { activityId: key + "-video-" + (i + 1), activityName: "Video · " + _lessonName });
				            });
				          });
				          document.querySelectorAll(".shell a[href]:not(.btn)").forEach(function (a) {
				            a.addEventListener("click", function () {
				              window.__xapiTracker.send("interacted", { activityId: key + "-link", activityName: (a.textContent || a.getAttribute("href") || "Link").trim().substring(0, 80) });
				            });
				          });
				        }
				      })();
				    </script>
				  </body>
				</html>
				""".formatted(
				escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + index),
				trackerTag,
				escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + index),
				heroIntroHtml,
				mainContentHtml,
				blocksHtml,
				nextHref,
				index,
				escapeJs(lesson.title() != null ? lesson.title() : "Lesson " + index),
				escapeJs(lesson.title() != null ? lesson.title() : "Lesson " + index),
				escapeJs(lesson.title() != null ? lesson.title() : "Lesson " + index)
		);
	}

	private String buildQuizHtml(ScormDraftQuizRequestDto quiz, int index, ScormDraftResponseDto draft, boolean includeXapiTracker) {
		String trackerTag = includeXapiTracker ? "<script src=\"../xapi-tracker.js\"></script>" : "";
		int passingScore = quiz.passingScore() != null
				? quiz.passingScore()
				: (draft.passingScore() != null ? draft.passingScore() : 80);

		StringBuilder questionsHtml = new StringBuilder();
		List<ScormDraftQuizQuestionRequestDto> questions = quiz.questions() != null ? quiz.questions() : List.of();
		for (int q = 0; q < questions.size(); q++) {
			ScormDraftQuizQuestionRequestDto question = questions.get(q);
			int points = question.points() != null ? question.points() : 1;
			String correct = question.correctAnswer() != null ? question.correctAnswer() : "";
			if ((correct == null || correct.isBlank()) && question.answers() != null) {
				correct = question.answers().stream()
						.filter(answer -> Boolean.TRUE.equals(answer.correct()))
						.map(ScormDraftQuizAnswerRequestDto::answerText)
						.findFirst()
						.orElse("");
			}

			questionsHtml.append("<div class=\"question\" data-qid=\"quiz-")
					.append(index).append("-q-").append(q + 1)
					.append("\" data-points=\"")
					.append(points)
					.append("\" data-correct=\"")
					.append(escapeHtml(correct))
					.append("\" data-prompt=\"")
					.append(escapeHtml(question.prompt() != null ? question.prompt() : "Question " + (q + 1)))
					.append("\">");
			questionsHtml.append("<h3>")
					.append(escapeHtml(question.prompt() != null ? question.prompt() : "Question " + (q + 1)))
					.append("</h3>");

			if (question.answers() != null && !question.answers().isEmpty()) {
				for (int a = 0; a < question.answers().size(); a++) {
					ScormDraftQuizAnswerRequestDto answer = question.answers().get(a);
					String answerText = answer.answerText() != null ? answer.answerText() : ("Option " + (a + 1));
					questionsHtml.append("<label class=\"option\"><input type=\"radio\" name=\"q")
							.append(q)
							.append("\" value=\"")
							.append(escapeHtml(answerText))
							.append("\" /> ")
							.append(escapeHtml(answerText))
							.append("</label>");
				}
			} else {
				questionsHtml.append("<input type=\"text\" name=\"q")
						.append(q)
						.append("\" style=\"width:100%%;padding:10px;border:1px solid #cbd5e1;border-radius:8px;\" />");
			}
			questionsHtml.append("</div>");
		}

		String nextHref = index < draft.quizzes().size()
				? ("quiz-" + (index + 1) + ".html")
				: "../index.html";

		String descriptionHtml = renderRichTextHtml(quiz.description());
		String heroDescriptionHtml = descriptionHtml.isBlank()
				? "<p>Answer all questions and submit to report your score.</p>"
				: "<div class=\"hero-copy\">" + descriptionHtml + "</div>";

		return """
				<!doctype html>
				<html lang="en">
				  <head>
				    <meta charset="utf-8" />
				    <meta name="viewport" content="width=device-width, initial-scale=1" />
				    <title>%s</title>
				    <link rel="stylesheet" href="../styles.css" />
				    <script src="../scorm_api.js"></script>
				    %s
				  </head>
				  <body>
				    <div class="shell">
				      <div class="hero">
				        <h1>%s</h1>
				        %s
				      </div>
				      <form id="quizForm">
				        %s
				        <div class="actions">
				          <button type="submit">Submit Quiz</button>
				          <a class="btn secondary" href="../index.html">Course Home</a>
				          <a class="btn secondary" href="%s">Continue</a>
				        </div>
				      </form>
				      <div id="result" class="result" style="display:none;"></div>
				      <div class="status" id="statusText"></div>
				    </div>
				    <script>
				      (function () {
				        var passingScore = %d;
				        var quizKey = "quiz-%d";
				        var quizName = "%s";
				        SCORM_API.initialize();
				        SCORM_API.setLocation(quizKey);
				        SCORM_API.commit();
				        if (window.__xapiTracker) window.__xapiTracker.send("attempted", { activityId: quizKey, activityName: quizName });

				        var quizForm = document.getElementById("quizForm");
				        var submitBtn = quizForm.querySelector("button[type=submit]");
				        var resultBox = document.getElementById("result");
				        var quizStatus = document.getElementById("statusText");

				        function readProgress() {
				          var progress = { lessons: {}, quizzes: {}, score: null };
				          try { var raw = SCORM_API.getSuspendData(); if (raw) progress = Object.assign(progress, JSON.parse(raw)); } catch (err) {}
				          var local = SCORM_API.readLocalProgress();
				          if (local) {
				            progress.lessons = Object.assign({}, progress.lessons, local.lessons || {});
				            progress.quizzes = Object.assign({}, progress.quizzes, local.quizzes || {});
				            if (local.score != null) progress.score = local.score;
				          }
				          if (!progress.quizzes) progress.quizzes = {};
				          return progress;
				        }

				        function lockPassed(score) {
				          quizForm.querySelectorAll("input").forEach(function (i) { i.disabled = true; });
				          if (submitBtn) { submitBtn.disabled = true; submitBtn.style.opacity = "0.5"; submitBtn.style.cursor = "not-allowed"; }
				          resultBox.style.display = "block";
				          resultBox.textContent = "You passed with " + score + "%%. This quiz is complete — retakes are disabled.";
				          quizStatus.textContent = "Quiz passed.";
				        }

				        var priorQuiz = readProgress().quizzes[quizKey];
				        if (priorQuiz && priorQuiz.passed) {
				          lockPassed(priorQuiz.score != null ? priorQuiz.score : passingScore);
				        }

				        quizForm.addEventListener("submit", function (event) {
				          event.preventDefault();
				          var nodes = Array.prototype.slice.call(document.querySelectorAll(".question"));
				          var earned = 0;
				          var possible = 0;

				          nodes.forEach(function (node, index) {
				            var points = Number(node.getAttribute("data-points") || "1");
				            var correct = String(node.getAttribute("data-correct") || "").trim().toLowerCase();
				            possible += points;
				            var selected = "";
				            var checked = node.querySelector("input[type=radio]:checked");
				            if (checked) {
				              selected = checked.value;
				            } else {
				              var text = node.querySelector("input[type=text]");
				              if (text) selected = text.value;
				            }
				            var isCorrect = String(selected || "").trim().toLowerCase() === correct && correct !== "";
				            if (isCorrect) {
				              earned += points;
				            }
				            if (window.__xapiTracker) {
				              window.__xapiTracker.send("answered", {
				                success: isCorrect,
				                response: selected,
				                activityId: node.getAttribute("data-qid") || (quizKey + "-q" + index),
				                activityName: node.getAttribute("data-prompt") || ""
				              });
				            }
				          });

				          var percent = possible > 0 ? Math.round((earned / possible) * 100) : 0;
				          var passed = percent >= passingScore;

				          var progress = readProgress();
				          progress.quizzes[quizKey] = { passed: passed, score: percent };
				          progress.score = percent;
				          progress.lastLocation = quizKey;

				          var _t = progress.total || 0, _pq = 0, _qs = progress.quizzes || {};
				          Object.keys(_qs).forEach(function (k) { var v = _qs[k]; if (v === true || (v && v.passed)) _pq++; });
				          if (_t > 0) progress.percent = Math.min(100, Math.round((Object.keys(progress.lessons || {}).length + _pq) / _t * 100));
				          SCORM_API.writeLocalProgress(progress);
				          SCORM_API.setSuspendData(progress);
				          SCORM_API.setScore(percent, 0, 100);
				          // Report the score now so it shows on the LMS, but leave completion to the
				          // course-home "Mark Complete" gate (which also requires all lessons opened).
				          SCORM_API.setStatus("incomplete");
				          SCORM_API.commit();
				          if (window.__xapiTracker) {
				            window.__xapiTracker.send(passed ? "passed" : "failed", { success: passed, activityId: quizKey, activityName: quizName, score: { scaled: percent / 100, raw: percent, min: 0, max: 100 } });
				          }

				          if (passed) {
				            lockPassed(percent);
				          } else {
				            resultBox.style.display = "block";
				            resultBox.textContent = "You scored " + percent + "%% — you need " + passingScore + "%% to pass. Review the lessons and try again.";
				            quizStatus.textContent = "Not passed yet. You can retake the quiz.";
				          }
				        });
				      })();
				    </script>
				  </body>
				</html>
				""".formatted(
				escapeHtml(quiz.title() != null ? quiz.title() : "Quiz " + index),
				trackerTag,
				escapeHtml(quiz.title() != null ? quiz.title() : "Quiz " + index),
				heroDescriptionHtml,
				questionsHtml.length() == 0 ? "<div class=\"panel\">No questions authored for this quiz.</div>" : questionsHtml,
				nextHref,
				passingScore,
				index,
				escapeJs(quiz.title() != null ? quiz.title() : "Quiz " + index)
		);
	}

	private String buildAssetsHtml(ScormDraftResponseDto draft, Map<Integer, String> localAssetPaths) {
		StringBuilder assetsHtml = new StringBuilder();
		for (int i = 0; i < draft.assets().size(); i++) {
			ScormDraftAssetRequestDto asset = draft.assets().get(i);
			String name = escapeHtml(asset.assetName() != null ? asset.assetName() : "Asset");
			String localPath = localAssetPaths.get(i);
			String href;
			if (localPath != null) {
				// Paths in ZIP are absolute from package root (content/assets/files/...). From assets/index.html go up once.
				href = escapeHtml(localPath.replace("content/assets/", "./"));
			} else {
				href = asset.assetUrl() != null ? escapeHtml(asset.assetUrl()) : "#";
			}
			String description = escapeHtml(asset.description() != null ? asset.description() : "");
			String mime = asset.mimeType() != null ? asset.mimeType().toLowerCase(Locale.ROOT) : "";

			assetsHtml.append("<li>");
			if (mime.startsWith("image/") && localPath != null) {
				assetsHtml.append("<div><img src=\"")
						.append(href)
						.append("\" alt=\"")
						.append(name)
						.append("\" style=\"max-width:100%;border-radius:12px;margin-bottom:8px;\" /></div>");
			} else if (mime.startsWith("video/") && localPath != null) {
				assetsHtml.append("<div><video controls src=\"")
						.append(href)
						.append("\" style=\"max-width:100%;border-radius:12px;margin-bottom:8px;\"></video></div>");
			} else if (mime.startsWith("audio/") && localPath != null) {
				assetsHtml.append("<div><audio controls src=\"")
						.append(href)
						.append("\" style=\"width:100%;margin-bottom:8px;\"></audio></div>");
			}
			assetsHtml.append("<a href=\"")
					.append(href)
					.append("\"")
					.append(localPath == null ? " target=\"_blank\" rel=\"noopener noreferrer\"" : "")
					.append(">")
					.append(name)
					.append("</a>");
			if (!description.isBlank()) {
				assetsHtml.append("<div>").append(description).append("</div>");
			}
			assetsHtml.append("</li>");
		}

		return """
				<!doctype html>
				<html lang="en">
				  <head>
				    <meta charset="utf-8" />
				    <meta name="viewport" content="width=device-width, initial-scale=1" />
				    <title>Course Assets</title>
				    <link rel="stylesheet" href="../styles.css" />
				    <script src="../scorm_api.js"></script>
				  </head>
				  <body>
				    <div class="shell">
				      <div class="hero">
				        <h1>Course Assets</h1>
				        <p>Supporting materials for %s</p>
				      </div>
				      <div class="panel">
				        <ul class="list">%s</ul>
				      </div>
				      <div class="actions">
				        <a class="btn secondary" href="../index.html">Course Home</a>
				      </div>
				    </div>
				    <script>
				      SCORM_API.initialize();
				      SCORM_API.setLocation("assets");
				      SCORM_API.commit();
				    </script>
				  </body>
				</html>
				""".formatted(
				escapeHtml(draft.title()),
				assetsHtml
		);
	}

	private String embedAssetIfPossible(ZipOutputStream zos, ScormDraftAssetRequestDto asset, int index) {
		if (asset == null || asset.assetUrl() == null || asset.assetUrl().isBlank()) {
			return null;
		}

		try {
			byte[] bytes = minioConfig.downloadBytes(asset.assetUrl());
			String safeName = sanitizeAssetFileName(asset.assetName(), asset.assetUrl(), index);
			String zipPath = "content/assets/files/" + safeName;
			addBinaryEntry(zos, zipPath, bytes);
			return zipPath;
		} catch (Exception ex) {
			// External URLs that are not in MinIO stay linked from the assets index page.
			return null;
		}
	}

	private String sanitizeAssetFileName(String assetName, String assetUrl, int index) {
		String base = assetName != null && !assetName.isBlank() ? assetName : "asset-" + index;
		String cleaned = base.replaceAll("[^a-zA-Z0-9._-]+", "-").replaceAll("-+", "-");
		if (cleaned.isBlank()) {
			cleaned = "asset-" + index;
		}

		String extension = "";
		if (assetUrl != null && assetUrl.contains(".")) {
			String path = assetUrl.split("\\?")[0];
			int lastDot = path.lastIndexOf('.');
			int lastSlash = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
			if (lastDot > lastSlash && lastDot > -1) {
				extension = path.substring(lastDot);
			}
		}
		if (extension.isBlank() && cleaned.contains(".")) {
			return cleaned;
		}
		if (!extension.isBlank() && !cleaned.toLowerCase(Locale.ROOT).endsWith(extension.toLowerCase(Locale.ROOT))) {
			return cleaned + extension;
		}
		return cleaned;
	}

	private void addBinaryEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
		ZipEntry entry = new ZipEntry(name);
		zos.putNextEntry(entry);
		zos.write(data);
		zos.closeEntry();
	}

	private String escapeHtml(String value) {
		if (value == null) {
			return "";
		}
		return value
				.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;");
	}

	/** Escapes a value for safe embedding inside a double-quoted JavaScript string literal. */
	private String escapeJs(String value) {
		if (value == null) {
			return "";
		}
		return value
				.replace("\\", "\\\\")
				.replace("\"", "\\\"")
				.replace("\n", " ")
				.replace("\r", " ")
				.replace("<", "\\u003C");
	}

	private String escapeXml(String value) {
		return escapeHtml(value);
	}

	private String renderRichTextHtml(String value) {
		return decodeHtmlEntities(value);
	}

	private String decodeHtmlEntities(String value) {
		if (value == null || value.isBlank()) {
			return "";
		}

		return value
				.replace("&nbsp;", " ")
				.replace("&amp;", "&")
				.replace("&lt;", "<")
				.replace("&gt;", ">")
				.replace("&quot;", "\"")
				.replace("&#39;", "'");
	}

	private String buildManifestResourceXml(String identifier, String href, List<String> files) {
		StringBuilder fileNodes = new StringBuilder();
		for (String file : files) {
			fileNodes.append("		                    <file href=\"")
					.append(escapeXml(file))
					.append("\"/>\n");
		}

		return """
		        <resource identifier="%s"
		                  type="webcontent"
		                  adlcp:scormtype="sco"
		                  href="%s">
		%s
		        </resource>
		        """.formatted(identifier, escapeXml(href), fileNodes);
	}

	private boolean hasEquivalentText(String first, String second) {
		return normalizeMarkup(first).equals(normalizeMarkup(second));
	}

	private String normalizeMarkup(String value) {
		if (value == null || value.isBlank()) {
			return "";
		}
		return decodeHtmlEntities(value)
				.replaceAll("(?s)<[^>]*>", " ")
				.replaceAll("\\s+", " ")
				.trim();
	}
}
