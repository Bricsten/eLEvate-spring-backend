package com.scorm.elevate.service.lookupService;

import com.scorm.elevate.dtos.lookup.CategoryOptionDto;
import com.scorm.elevate.dtos.lookup.DepartmentRequestDto;
import com.scorm.elevate.dtos.lookup.DepartmentResponseDto;
import com.scorm.elevate.entity.department.Department;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.departmentRepository.DepartmentRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class LookupService {

	// Default categories seeded on reset. Admins manage this list in Settings and
	// pick from it when creating a course or SCORM package (stored as a free string).
	private static final List<String> DEFAULT_DEPARTMENTS = List.of(
			"Leadership Development",
			"Compliance Training",
			"Safety Training",
			"Soft Skills",
			"Sales Training",
			"Customer Service",
			"Technical Skills",
			"Product Knowledge",
			"Onboarding",
			"Other"
	);

	private final DepartmentRepository departmentRepository;

	/** Course/SCORM categories are the admin-managed list; the value stored is the category name. */
	public List<CategoryOptionDto> listCategories() {
		return departmentRepository.findAllByOrderByNameAsc()
				.stream()
				.map(department -> new CategoryOptionDto(department.getName(), department.getName()))
				.toList();
	}

	public List<DepartmentResponseDto> listDepartments() {
		return departmentRepository.findAllByOrderByNameAsc()
				.stream()
				.map(this::toDto)
				.toList();
	}

	@Transactional
	public DepartmentResponseDto createDepartment(DepartmentRequestDto request) {
		String normalized = normalizeName(request.name());
		if (!StringUtils.hasText(normalized)) {
			throw new BadRequestException("Department name is required");
		}

		departmentRepository.findByNameIgnoreCase(normalized)
				.ifPresent(existing -> {
					throw new BadRequestException("Department already exists");
				});

		Department saved = departmentRepository.save(
				Department.builder()
						.name(normalized)
						.build()
		);
		return toDto(saved);
	}

	@Transactional
	public void deleteDepartment(String departmentId) {
		Department department = departmentRepository.findById(java.util.UUID.fromString(departmentId))
				.orElseThrow(() -> new NotFoundException("Department not found"));
		departmentRepository.delete(department);
	}

	@Transactional
	public List<DepartmentResponseDto> resetDepartments() {
		departmentRepository.deleteAllInBatch();
		List<Department> defaults = DEFAULT_DEPARTMENTS.stream()
				.map(name -> Department.builder().name(name).build())
				.toList();
		return departmentRepository.saveAll(defaults).stream()
				.sorted(Comparator.comparing(Department::getName, String.CASE_INSENSITIVE_ORDER))
				.map(this::toDto)
				.toList();
	}

	private DepartmentResponseDto toDto(Department department) {
		return new DepartmentResponseDto(
				department.getId(),
				department.getName(),
				department.getCreatedAt(),
				department.getUpdatedAt()
		);
	}

	private String normalizeName(String name) {
		return name == null
				? ""
				: name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT).chars().count() == 0
				? ""
				: name.trim().replaceAll("\\s+", " ");
	}
}
