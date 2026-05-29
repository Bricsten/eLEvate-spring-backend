package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.dtos.scormSession.ScormSessionResponseDto;

public record ScormLaunchContextResponseDto(
		CreateScormContentResponseDto packageDetails,
		ScormManifestResponseDto manifest,
		ScormSessionResponseDto session,
		String launchUrl,
		String downloadUrl
) {}
