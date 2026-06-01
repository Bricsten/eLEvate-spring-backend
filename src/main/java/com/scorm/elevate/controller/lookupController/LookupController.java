package com.scorm.elevate.controller.lookupController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.lookup.CategoryOptionDto;
import com.scorm.elevate.dtos.lookup.DepartmentRequestDto;
import com.scorm.elevate.dtos.lookup.DepartmentResponseDto;
import com.scorm.elevate.service.lookupService.LookupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/${api.version}/lookups")
@Tag(name = "Lookup Endpoints", description = "Shared lookups for departments and categories")
@RequiredArgsConstructor
public class LookupController {

	private final LookupService lookupService;

	@GetMapping("/categories")
	@Operation(summary = "List course categories", description = "Returns the category options used by course and SCORM creation forms")
	public ResponseEntity<CustomSuccessResponseMessage<List<CategoryOptionDto>>> listCategories() {
		List<CategoryOptionDto> data = lookupService.listCategories();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Categories fetched successfully",
				HttpStatus.OK.value(),
				data
		));
	}

	@GetMapping("/departments")
	@Operation(summary = "List departments", description = "Returns the organization departments used by settings and analytics")
	public ResponseEntity<CustomSuccessResponseMessage<List<DepartmentResponseDto>>> listDepartments() {
		List<DepartmentResponseDto> data = lookupService.listDepartments();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Departments fetched successfully",
				HttpStatus.OK.value(),
				data
		));
	}

	@PostMapping("/departments")
	@Operation(summary = "Create department", description = "Adds a new department to the organization lookup list")
	public ResponseEntity<CustomSuccessResponseMessage<DepartmentResponseDto>> createDepartment(
			@Valid @RequestBody DepartmentRequestDto request
	) {
		DepartmentResponseDto data = lookupService.createDepartment(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(new CustomSuccessResponseMessage<>(
				"Department created successfully",
				HttpStatus.CREATED.value(),
				data
		));
	}

	@DeleteMapping("/departments/{id}")
	@Operation(summary = "Delete department", description = "Deletes a department from the organization lookup list")
	public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteDepartment(@PathVariable String id) {
		lookupService.deleteDepartment(id);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Department deleted successfully",
				HttpStatus.OK.value(),
				null
		));
	}

	@PostMapping("/departments/reset")
	@Operation(summary = "Reset departments", description = "Restores the default department list")
	public ResponseEntity<CustomSuccessResponseMessage<List<DepartmentResponseDto>>> resetDepartments() {
		List<DepartmentResponseDto> data = lookupService.resetDepartments();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Departments reset successfully",
				HttpStatus.OK.value(),
				data
		));
	}
}
