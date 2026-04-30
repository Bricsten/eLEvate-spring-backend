package com.scorm.elevate.mappers.questionMapper;

import com.scorm.elevate.dtos.question.CreateQuestionRequestDto;
import com.scorm.elevate.dtos.question.CreateQuestionResponseDto;
import com.scorm.elevate.entity.question.Question;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface QuestionMapper {
	
	@Mapping(target = "id",        ignore = true)
	@Mapping(target = "module",    ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	Question toEntity(CreateQuestionRequestDto dto);
	
	CreateQuestionResponseDto toResponseDto(Question question);
}