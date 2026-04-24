package com.scorm.elevate.mappers.reviewMapper;

import com.scorm.elevate.dtos.review.CreateReviewRequestDto;
import com.scorm.elevate.dtos.review.CreateReviewResponseDto;
import com.scorm.elevate.entity.review.Review;
import com.scorm.elevate.entity.user.User;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface ReviewMapper {

		@Mapping(target = "id",        ignore = true)
		@Mapping(target = "createdAt", ignore = true)
		@Mapping(target = "updatedAt", ignore = true)
		@Mapping(target = "student",   ignore = true)
		Review toEntity(CreateReviewRequestDto dto);
		
		@Mapping(target = "studentId",   source = "student.id")
		@Mapping(target = "studentName", source = "student", qualifiedByName = "mapStudentName")
		CreateReviewResponseDto toResponseDto(Review review);
		
		@Named("mapStudentName")
		default String mapStudentName(User student) {
			if (student == null) return null;
			return student.getFirstName() + " " + student.getLastName();
		}
}