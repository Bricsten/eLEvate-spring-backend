package com.scorm.elevate.mappers.quizMapper;

import com.scorm.elevate.dtos.quiz.CreateQuizRequestDto;
import com.scorm.elevate.dtos.quiz.CreateQuizResponseDto;
import com.scorm.elevate.entity.quiz.Quiz;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface QuizMapper {

	@Mapping(target = "id",        ignore = true)
	@Mapping(target = "module",    ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	Quiz toEntity(CreateQuizRequestDto dto);
	
	CreateQuizResponseDto toResponseDto(Quiz quiz);
}