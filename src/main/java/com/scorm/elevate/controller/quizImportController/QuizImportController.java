package com.scorm.elevate.controller.quizImportController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.quizImport.QuizImportResponseDto;
import com.scorm.elevate.service.quizImportService.QuizImportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/${api.version}/quiz-imports")
@RequiredArgsConstructor
@Tag(name = "Quiz Import Endpoints", description = "Parse uploaded quiz files (QTI) into questions to prefill quiz builders")
public class QuizImportController {

	private final QuizImportService quizImportService;

	@Operation(
			summary = "Parse an uploaded quiz file",
			description = "Parses a QTI (.zip) quiz export into normalized questions used to prefill the "
					+ "course-creation and SCORM quiz builders. No data is persisted."
	)
	@ApiResponse(responseCode = "200", description = "Quiz parsed successfully")
	@PostMapping(value = "/parse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<CustomSuccessResponseMessage<QuizImportResponseDto>> parse(
			@RequestPart("file") MultipartFile file
	) {
		QuizImportResponseDto response = quizImportService.parse(file);
		return ResponseEntity.ok(
				new CustomSuccessResponseMessage<>("Quiz parsed successfully", 200, response)
		);
	}
}
