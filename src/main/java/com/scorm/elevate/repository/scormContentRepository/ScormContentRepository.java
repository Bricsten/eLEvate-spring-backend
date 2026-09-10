package com.scorm.elevate.repository.scormContentRepository;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface ScormContentRepository  extends JpaRepository < ScormContent, UUID >,
		                                                 JpaSpecificationExecutor<ScormContent> {

		/** Used when copying a package, so two packages never share a title. */
		boolean existsByTitleIgnoreCase(String title);

		@Query("""
		    SELECT s FROM ScormContent s
		    WHERE (:keyword IS NULL OR
		           LOWER(s.title)       LIKE LOWER(CONCAT('%', :keyword, '%')) OR
		           LOWER(s.description) LIKE LOWER(CONCAT('%', :keyword, '%')) OR
		           LOWER(s.tags)        LIKE LOWER(CONCAT('%', :keyword, '%')) OR
		           LOWER(s.keywords)    LIKE LOWER(CONCAT('%', :keyword, '%')) OR
		           LOWER(s.authorName)  LIKE LOWER(CONCAT('%', :keyword, '%'))
		          )
		      AND (:category   IS NULL OR s.category   = :category)
		      AND (:difficulty IS NULL OR s.difficulty = :difficulty)
		      AND (:language   IS NULL OR s.language   = :language)
		      AND (:visibility IS NULL OR s.visibility = :visibility)
		      AND (:status     IS NULL OR s.status     = :status)
		    """)
		Page <ScormContent> searchWithFilters(
				@Param ("keyword")    String keyword,
				@Param("category") String category,
				@Param("difficulty") DifficultyType difficulty,
				@Param("language") LanguageType language,
				@Param("visibility") ContentVisibilityType visibility,
				@Param("status") ScormStatus status,
				Pageable pageable
		);
		long countByStatus(ScormStatus status);
}
