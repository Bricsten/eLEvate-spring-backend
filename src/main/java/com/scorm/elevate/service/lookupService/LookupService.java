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

	private static final List<String> DEFAULT_DEPARTMENTS = List.of(
			"Sales",
			"Engineering",
			"Marketing",
			"Operations",
			"Customer Support",
			"HR",
			"Finance",
			"Legal"
	);

	private final DepartmentRepository departmentRepository;

	public List<CategoryOptionDto> listCategories() {
		List<CategoryOptionDto> options = new ArrayList<>();

		for (CategoryType categoryType : CategoryType.values()) {
			switch (categoryType) {
				case LEADERSHIP -> options.add(new CategoryOptionDto(categoryType.name(), "Leadership Development"));
				case COMPLIANCE -> {
					options.add(new CategoryOptionDto(categoryType.name(), "Compliance Training"));
					options.add(new CategoryOptionDto(categoryType.name(), "Safety Training"));
				}
				case PROFESSIONAL -> {
					options.add(new CategoryOptionDto(categoryType.name(), "Soft Skills"));
					options.add(new CategoryOptionDto(categoryType.name(), "Sales Training"));
					options.add(new CategoryOptionDto(categoryType.name(), "Customer Service"));
				}
				case TECHNICAL -> {
					options.add(new CategoryOptionDto(categoryType.name(), "Technical Skills"));
					options.add(new CategoryOptionDto(categoryType.name(), "Product Knowledge"));
				}
				case ONBOARDING -> options.add(new CategoryOptionDto(categoryType.name(), "Onboarding"));
				case OTHERS -> options.add(new CategoryOptionDto(categoryType.name(), "Other"));
			}
		}

		return options;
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
