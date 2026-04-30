package com.scorm.elevate.utils.courseSpecification;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.LanguageType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public class CourseSpecification {

public static Specification < Course > withFilters(
		String keyword, CategoryType category, LanguageType language
) {
	return (root, query, cb) -> {
		List < Predicate > predicates = new ArrayList <> ();
		
		if (keyword != null && !keyword.isBlank()) {
			String pattern = "%" + keyword.toLowerCase() + "%";
			predicates.add(cb.or(
					cb.like(cb.lower(root.get("title")), pattern),
					cb.like(cb.lower(root.get("description")), pattern)
			));
		}
		
		if (category != null) {
			predicates.add(cb.equal(root.get("category"), category));
		}
		
		if (language != null) {
			predicates.add(cb.equal(root.get("language"), language));
		}
		
		return cb.and(predicates.toArray(new Predicate[0]));
	};
}
}