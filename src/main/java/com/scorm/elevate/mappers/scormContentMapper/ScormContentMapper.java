package com.scorm.elevate.mappers.scormContentMapper;

import com.scorm.elevate.dtos.scormContent.CreateScormContentRequestDto;
import com.scorm.elevate.dtos.scormContent.CreateScormContentResponseDto;
import com.scorm.elevate.entity.scormContent.ScormContent;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface ScormContentMapper {
	
	@Mapping(target = "thumbnail", ignore = true)
	@Mapping(target = "uploadPackages", ignore = true)
	@Mapping ( target = "id", ignore = true)
	@Mapping(target = "status", ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	ScormContent toEntity( CreateScormContentRequestDto  createScormContentRequestDto);
	
	CreateScormContentResponseDto toDto( ScormContent scormContent );
}
