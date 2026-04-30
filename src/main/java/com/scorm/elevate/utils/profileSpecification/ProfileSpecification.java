package com.scorm.elevate.utils.profileSpecification;

import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.enums.GenderType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.util.ArrayList;
import java.util.List;

public class ProfileSpecification {
		
		public static Specification<Profile> withFilters(
				String fullName,
				String email,
				String city,
				String country,
				String postalCode,
				GenderType gender,
				String phone
		) {
			return (root, query, cb) -> {
				List<Predicate> predicates = new ArrayList<>();
				
				if (isPresent(fullName)) {
					predicates.add(cb.like(cb.lower(root.get("fullName")), contains(fullName)));
				}
				if (isPresent(email)) {
					predicates.add(cb.like(cb.lower(root.get("email")), contains(email)));
				}
				if (isPresent(city)) {
					predicates.add(cb.like(cb.lower(root.get("city")), contains(city)));
				}
				if (isPresent(country)) {
					predicates.add(cb.like(cb.lower(root.get("country")), contains(country)));
				}
				if (isPresent(postalCode)) {
					predicates.add(cb.like(cb.lower(root.get("postalCode")), contains(postalCode)));
				}
				if (gender != null) {
					predicates.add(cb.equal(root.get("gender"), gender));
				}
				if (isPresent(phone)) {
					predicates.add(cb.like(root.get("phoneNumber"), contains(phone)));
				}
				
				return cb.and(predicates.toArray(new Predicate[0]));
			};
		}
		
		public static Specification<Profile> withKeyword(String keyword) {
			return (root, query, cb) -> {
				if (!isPresent(keyword)) return cb.conjunction();
				
				String pattern = contains(keyword);
				return cb.or(
						cb.like(cb.lower(root.get("fullName")), pattern),
						cb.like(cb.lower(root.get("email")), pattern),
						cb.like(cb.lower(root.get("city")), pattern),
						cb.like(cb.lower(root.get("country")), pattern),
						cb.like(cb.lower(root.get("phoneNumber")), pattern)
				);
			};
		}
		
		public static Specification<Profile> withKeywordAndFilters(
				String keyword,
				String fullName,
				String email,
				String city,
				String country,
				String postalCode,
				GenderType gender,
				String phone
		) {
			return Specification.allOf(
					withKeyword(keyword),
					withFilters(fullName, email, city, country, postalCode, gender, phone)
			);
		}
		
		
		private static boolean isPresent(String value) {
			return value != null && !value.isBlank();
		}
		
		private static String contains(String value) {
			return "%" + value.toLowerCase() + "%";
		}
}