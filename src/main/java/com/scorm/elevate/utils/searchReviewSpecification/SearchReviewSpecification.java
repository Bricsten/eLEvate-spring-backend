package com.scorm.elevate.utils.searchReviewSpecification;

import com.scorm.elevate.entity.review.Review;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class SearchReviewSpecification {
	
		public static Specification<Review> hasStudentId(UUID studentId) {
			return (root, query, cb) ->
					       studentId == null ? null
							       : cb.equal(root.get("student").get("id"), studentId);
		}
		

		public static Specification<Review> hasRating(Integer rating) {
			return (root, query, cb) ->
					       rating == null ? null
							       : cb.equal(root.get("rating"), rating);
		}
		
		public static Specification<Review> hasMinRating(Integer minRating) {
			return (root, query, cb) ->
					       minRating == null ? null
							       : cb.greaterThanOrEqualTo(root.get("rating"), minRating);
		}
		
		public static Specification<Review> hasMaxRating(Integer maxRating) {
			return (root, query, cb) ->
					       maxRating == null ? null
							       : cb.lessThanOrEqualTo(root.get("rating"), maxRating);
		}
		

		public static Specification<Review> descriptionContains(String keyword) {
			return (root, query, cb) ->
					       keyword == null || keyword.isBlank() ? null
							       : cb.like(cb.lower(root.get("description")),
							       "%" + keyword.toLowerCase() + "%");
		}
		

		public static Specification<Review> createdAfter(Instant from) {
			return (root, query, cb) ->
					       from == null ? null
							       : cb.greaterThanOrEqualTo(root.get("createdAt"), from);
		}
		

		public static Specification<Review> createdBefore(Instant to) {
			return (root, query, cb) ->
					       to == null ? null
							       : cb.lessThanOrEqualTo(root.get("createdAt"), to);
		}
		

		public static Specification<Review> hasImage(Boolean hasImage) {
			return (root, query, cb) -> {
				if (hasImage == null) return null;
				return hasImage
						       ? cb.isNotNull(root.get("imageURL"))
						       : cb.isNull(root.get("imageURL"));
			};
		}
		
		public static Specification<Review> buildFilter(
				UUID      studentId,
				Integer   rating,
				Integer   minRating,
				Integer   maxRating,
				String    keyword,
				Instant   from,
				Instant   to,
				Boolean   hasImage
		) {
			return (root, query, cb) -> {
				List<Predicate> predicates = new ArrayList<>();
				
				if (studentId != null)
					predicates.add(cb.equal(root.get("student").get("id"), studentId));
				
				if (rating != null)
					predicates.add(cb.equal(root.get("rating"), rating));
				
				if (minRating != null)
					predicates.add(cb.greaterThanOrEqualTo(root.get("rating"), minRating));
				
				if (maxRating != null)
					predicates.add(cb.lessThanOrEqualTo(root.get("rating"), maxRating));
				
				if (keyword != null && !keyword.isBlank())
					predicates.add(cb.like(cb.lower(root.get("description")),
							"%" + keyword.toLowerCase() + "%"));
				
				if (from != null)
					predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
				
				if (to != null)
					predicates.add(cb.lessThanOrEqualTo(root.get("createdAt"), to));
				
				if (hasImage != null)
					predicates.add(hasImage
							               ? cb.isNotNull(root.get("imageURL"))
							               : cb.isNull(root.get("imageURL")));
				
				return cb.and(predicates.toArray(new Predicate[0]));
			};
		}
}