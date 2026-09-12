package com.scorm.elevate.controller.adminConsoleController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.adminConsole.LearnerOverviewDto;
import com.scorm.elevate.dtos.adminConsole.PendingSubmissionDto;
import com.scorm.elevate.dtos.audit.AuditEntryDto;
import com.scorm.elevate.service.adminConsoleService.AdminConsoleService;
import com.scorm.elevate.service.auditService.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * The questions an administrator asks that had no screen.
 *
 * <p>Staff only, on every route: these answer across all learners and all
 * courses, which is precisely what a learner must not be able to do.
 */
@RestController
@RequestMapping("/api/${api.version}/admin/console")
@RequiredArgsConstructor
@Tag(name = "Admin Console", description = "Marking queue, learner standing, and the audit trail")
public class AdminConsoleController {

	private final AdminConsoleService adminConsoleService;
	private final AuditService auditService;

	@Operation(
			summary = "Everything waiting to be marked",
			description = """
					Submissions could be listed only one assignment at a time, so finding
					out whether anything was waiting meant opening every assignment in
					turn. Work sat unmarked because nobody knew it was there.
					"""
	)
	@GetMapping("/pending-submissions")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<PendingSubmissionDto>>> pendingSubmissions() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Pending submissions fetched successfully", 200, adminConsoleService.pendingSubmissions()
		));
	}

	@Operation(
			summary = "One learner's whole standing",
			description = """
					Answering "how is this person getting on?" needed a course list, a
					progress screen, a certificates tab and an assignments screen, each
					filtered by hand.
					"""
	)
	@GetMapping("/learners/{learnerId}")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<LearnerOverviewDto>> learnerOverview(
			@PathVariable UUID learnerId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Learner overview fetched successfully", 200, adminConsoleService.learnerOverview(learnerId)
		));
	}

	@Operation(
			summary = "What has been done, and by whom",
			description = """
					Access withdrawn, a role changed, a certificate revoked, a course
					deleted -- all of it happened and left no record, so when a learner
					asked why they had lost a course they were halfway through, nobody
					could say.
					"""
	)
	@GetMapping("/audit")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
	public ResponseEntity<CustomSuccessResponseMessage<List<AuditEntryDto>>> audit(
			@RequestParam(required = false) String targetType,
			@RequestParam(required = false) UUID targetId
	) {
		List<AuditEntryDto> entries = (targetType != null && targetId != null)
				                              ? auditService.forTarget(targetType, targetId)
				                              : auditService.recent();

		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Audit entries fetched successfully", 200, entries
		));
	}
}
