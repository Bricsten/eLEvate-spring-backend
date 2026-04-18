package com.scorm.elevate.dtos.auth;
import java.util.List;
public record BulkInviteResultDto(
		int totalRequested,
		int successCount,
		int skippedCount,
		int failedCount,
		List<String> skipped,
		List<String> failed
) {}
