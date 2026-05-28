package com.scorm.elevate.service.scormDraftService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.scormDraft.*;
import com.scorm.elevate.entity.scormAsset.ScormAsset;
import com.scorm.elevate.entity.scormBlock.ScormBlock;
import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
import com.scorm.elevate.entity.scormLesson.ScormLesson;
import com.scorm.elevate.entity.scormQuiz.ScormQuiz;
import com.scorm.elevate.entity.scormQuizAnswer.ScormQuizAnswer;
import com.scorm.elevate.entity.scormQuizQuestion.ScormQuizQuestion;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.scormAssetRepository.ScormAssetRepository;
import com.scorm.elevate.repository.scormBlockRepository.ScormBlockRepository;
import com.scorm.elevate.repository.scormDraftRepository.ScormPackageDraftRepository;
import com.scorm.elevate.repository.scormLessonRepository.ScormLessonRepository;
import com.scorm.elevate.repository.scormQuizAnswerRepository.ScormQuizAnswerRepository;
import com.scorm.elevate.repository.scormQuizQuestionRepository.ScormQuizQuestionRepository;
import com.scorm.elevate.repository.scormQuizRepository.ScormQuizRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
public class ScormDraftService {

	private final ScormPackageDraftRepository draftRepository;
	private final ScormLessonRepository lessonRepository;
	private final ScormBlockRepository blockRepository;
	private final ScormQuizRepository quizRepository;
	private final ScormQuizQuestionRepository questionRepository;
	private final ScormQuizAnswerRepository answerRepository;
	private final ScormAssetRepository assetRepository;
	private final ObjectMapper objectMapper;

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
		return draftRepository.findAll()
				.stream()
				.map(draft -> toResponse(loadDraftGraph(draft.getId())))
				.toList();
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

	@Transactional(readOnly = true)
	public byte[] exportDraft(UUID id) {
		ScormPackageDraft draft = loadDraftGraph(id);
		ScormDraftResponseDto snapshot = toResponse(draft);

		try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
		     ZipOutputStream zos = new ZipOutputStream(baos)) {
			addTextEntry(zos, "imsmanifest.xml", buildManifestXml(snapshot));
			addTextEntry(zos, "content/index.html", buildIndexHtml(snapshot));
			addTextEntry(zos, "content/course.json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(snapshot));

			for (int i = 0; i < snapshot.lessons().size(); i++) {
				ScormDraftLessonRequestDto lesson = snapshot.lessons().get(i);
				String lessonFile = "content/lessons/lesson-" + (i + 1) + ".html";
				addTextEntry(zos, lessonFile, buildLessonHtml(lesson, i + 1));
			}

			zos.finish();
			return baos.toByteArray();
		} catch (IOException ex) {
			throw new IllegalStateException("Failed to export authored SCORM draft", ex);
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
			com.scorm.elevate.enums.CategoryType category,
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
		if (passingScore != null) draft.setPassingScore(passingScore);
		if (maxAttempts != null) draft.setMaxAttempts(maxAttempts);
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

	private String buildManifestXml(ScormDraftResponseDto draft) {
		String title = escapeXml(draft.title());
		String launchFile = escapeXml(draft.launchFile() != null ? draft.launchFile() : "content/index.html");
		return """
				<?xml version="1.0" encoding="UTF-8"?>
				<manifest identifier="draft-%s" version="%s">
				  <organizations default="ORG-1">
				    <organization identifier="ORG-1">
				      <title>%s</title>
				      <item identifier="ITEM-1" identifierref="RES-1">
				        <title>%s</title>
				      </item>
				    </organization>
				  </organizations>
				  <resources>
				    <resource identifier="RES-1" type="webcontent" adlcp:scormtype="sco" href="%s" xmlns:adlcp="http://www.adlnet.org/xsd/adlcp_v1p3">
				      <file href="%s" />
				    </resource>
				  </resources>
				</manifest>
				""".formatted(
				draft.id(),
				escapeXml(draft.packageVersion() != null ? draft.packageVersion().toString() : "1"),
				title,
				title,
				launchFile,
				launchFile
		);
	}

	private String buildIndexHtml(ScormDraftResponseDto draft) {
		StringBuilder lessonsHtml = new StringBuilder();
		for (int i = 0; i < draft.lessons().size(); i++) {
			ScormDraftLessonRequestDto lesson = draft.lessons().get(i);
			lessonsHtml.append("<li><a href=\"lessons/lesson-")
					.append(i + 1)
					.append(".html\">")
					.append(escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + (i + 1)))
					.append("</a></li>");
		}

		StringBuilder quizzesHtml = new StringBuilder();
		for (ScormDraftQuizRequestDto quiz : draft.quizzes()) {
			quizzesHtml.append("<li>")
					.append(escapeHtml(quiz.title() != null ? quiz.title() : "Quiz"))
					.append("</li>");
		}

		StringBuilder assetsHtml = new StringBuilder();
		for (ScormDraftAssetRequestDto asset : draft.assets()) {
			assetsHtml.append("<li>")
					.append(escapeHtml(asset.assetName() != null ? asset.assetName() : "Asset"))
					.append("</li>");
		}

		return """
				<!doctype html>
				<html lang="en">
				  <head>
				    <meta charset="utf-8" />
				    <meta name="viewport" content="width=device-width, initial-scale=1" />
				    <title>%s</title>
				    <style>
				      body { font-family: Arial, sans-serif; padding: 32px; line-height: 1.5; color: #0f172a; }
				      h1, h2 { margin-bottom: 0.5rem; }
				      ul { padding-left: 1.25rem; }
				      .panel { margin-top: 24px; padding: 16px; border: 1px solid #cbd5e1; border-radius: 12px; }
				    </style>
				  </head>
				  <body>
				    <h1>%s</h1>
				    <p>%s</p>
				    <div class="panel">
				      <h2>Lessons</h2>
				      <ul>%s</ul>
				    </div>
				    <div class="panel">
				      <h2>Quizzes</h2>
				      <ul>%s</ul>
				    </div>
				    <div class="panel">
				      <h2>Assets</h2>
				      <ul>%s</ul>
				    </div>
				  </body>
				</html>
				""".formatted(
				escapeHtml(draft.title()),
				escapeHtml(draft.title()),
				escapeHtml(draft.description()),
				lessonsHtml,
				quizzesHtml,
				assetsHtml
		);
	}

	private String buildLessonHtml(ScormDraftLessonRequestDto lesson, int index) {
		return """
				<!doctype html>
				<html lang="en">
				  <head>
				    <meta charset="utf-8" />
				    <meta name="viewport" content="width=device-width, initial-scale=1" />
				    <title>%s</title>
				  </head>
				  <body style="font-family: Arial, sans-serif; padding: 32px;">
				    <h1>%s</h1>
				    <div>%s</div>
				  </body>
				</html>
				""".formatted(
				escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + index),
				escapeHtml(lesson.title() != null ? lesson.title() : "Lesson " + index),
				lesson.contentHtml() != null ? lesson.contentHtml() : ""
		);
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

	private String escapeXml(String value) {
		return escapeHtml(value);
	}
}
