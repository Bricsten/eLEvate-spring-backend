package com.scorm.elevate.mappers.feedBackMapper;

import com.scorm.elevate.dtos.feedback.FeedBackRequestDTO;
import com.scorm.elevate.dtos.feedback.FeedBackResponseDTO;
import com.scorm.elevate.entity.feedBack.FeedBack;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface FeedBackMapper {
	
		@Mapping(target = "id", ignore = true)
		@Mapping(target = "createdAt", ignore = true)
		@Mapping(target = "updatedAt", ignore = true)
		FeedBack toEntity( FeedBackRequestDTO requestDTO);

		FeedBackResponseDTO toResponseDTO(FeedBack feedBack);
}