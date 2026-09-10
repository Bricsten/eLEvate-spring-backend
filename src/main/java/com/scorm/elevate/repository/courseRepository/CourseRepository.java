package com.scorm.elevate.repository.courseRepository;
import com.scorm.elevate.entity.course.Course;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface CourseRepository extends JpaRepository<Course, UUID>, JpaSpecificationExecutor<Course> {

		/** Used when copying a course, so two courses never share a title. */
		boolean existsByTitleIgnoreCase(String title);

	
	    long countBy();
}