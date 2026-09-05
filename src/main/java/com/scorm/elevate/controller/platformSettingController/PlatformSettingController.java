package com.scorm.elevate.controller.platformSettingController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.platformSetting.PlatformSettingsUpdateRequestDto;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/${api.version}/settings")
@RequiredArgsConstructor
@Tag(name = "Platform Settings", description = "Read and write platform-wide configuration")
public class PlatformSettingController {

	private final PlatformSettingService platformSettingService;

	@Operation(
			summary = "Read publicly visible settings",
			description = "Branding and formatting needed before sign-in. No security policy is exposed."
	)
	@GetMapping("/public")
	@ResponseStatus(HttpStatus.OK)
	public ResponseEntity<CustomSuccessResponseMessage<Map<String, String>>> getPublicSettings() {
		return ResponseEntity.ok(
				new CustomSuccessResponseMessage<>(
						"Public settings retrieved successfully.",
						HttpStatus.OK.value(),
						platformSettingService.getPublicSettings()
				)
		);
	}

	@Operation(summary = "Read all platform settings")
	@GetMapping
	@ResponseStatus(HttpStatus.OK)
	public ResponseEntity<CustomSuccessResponseMessage<Map<String, String>>> getSettings() {
		return ResponseEntity.ok(
				new CustomSuccessResponseMessage<>(
						"Settings retrieved successfully.",
						HttpStatus.OK.value(),
						platformSettingService.getAllSettings()
				)
		);
	}

	@Operation(
			summary = "Save platform settings",
			description = "Writes the supplied keys. Keys not included are left unchanged."
	)
	@PutMapping
	@ResponseStatus(HttpStatus.OK)
	public ResponseEntity<CustomSuccessResponseMessage<Map<String, String>>> updateSettings(
			@Valid @RequestBody PlatformSettingsUpdateRequestDto requestDto
	) {
		return ResponseEntity.ok(
				new CustomSuccessResponseMessage<>(
						"Settings saved successfully.",
						HttpStatus.OK.value(),
						platformSettingService.updateSettings(requestDto.settings())
				)
		);
	}
}
