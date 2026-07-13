package com.scorm.elevate.utils.scormContentSpecification;

import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public class ScormContentSpecification {

		public static Specification<ScormContent> withFilters(
				String keyword,
				CategoryType category,
				DifficultyType difficulty,
				LanguageType language,
				ContentVisibilityType visibility,
				ScormStatus status
		) {
			return (root, query, cb) -> {
				List<Predicate> predicates = new ArrayList<>();
				
				if (keyword != null && !keyword.isBlank()) {
					String pattern = "%" + keyword.toLowerCase() + "%";
					predicates.add(cb.or(
							cb.like(cb.lower(root.get("title")),       pattern),
							cb.like(cb.lower(root.get("description")), pattern),
							cb.like(cb.lower(root.get("tags")),        pattern),
							cb.like(cb.lower(root.get("keywords")),    pattern),
							cb.like(cb.lower(root.get("authorName")),  pattern)
					));
				}
				
				if (category   != null) predicates.add(cb.equal(root.get("category"),   category));
				if (difficulty != null) predicates.add(cb.equal(root.get("difficulty"), difficulty));
				if (language   != null) predicates.add(cb.equal(root.get("language"),   language));
				if (visibility != null) predicates.add(cb.equal(root.get("visibility"), visibility));
				if (status     != null) predicates.add(cb.equal(root.get("status"),     status));
				
				return cb.and(predicates.toArray(new Predicate[0]));
			};
		}
}
