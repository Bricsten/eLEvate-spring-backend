package com.scorm.elevate.repository.courseRepository;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.LanguageType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID> {

	@Query("""
	            SELECT c FROM Course c
	            WHERE (:keyword  IS NULL OR LOWER(c.title)       LIKE LOWER(CONCAT('%', :keyword,  '%'))
	                                     OR LOWER(c.description) LIKE LOWER(CONCAT('%', :keyword,  '%')))
	            AND   (:category IS NULL OR c.category  = :category)
	            AND   (:language IS NULL OR c.language  = :language)
	            """)
	Page<Course> search(
			@Param("keyword")  String       keyword,
			@Param("category") CategoryType category,
			@Param("language") LanguageType language,
			Pageable pageable
	);
	
	long countBy();
}