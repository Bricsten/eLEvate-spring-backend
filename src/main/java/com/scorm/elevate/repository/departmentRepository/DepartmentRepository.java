package com.scorm.elevate.repository.departmentRepository;

import com.scorm.elevate.entity.department.Department;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID> {
	List<Department> findAllByOrderByNameAsc();

	Optional<Department> findByNameIgnoreCase(String name);

	boolean existsByNameIgnoreCase(String name);
}
