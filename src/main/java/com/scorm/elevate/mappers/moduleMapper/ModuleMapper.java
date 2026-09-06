package com.scorm.elevate.mappers.moduleMapper;

import com.scorm.elevate.dtos.module.CreateModuleRequestDto;
import com.scorm.elevate.dtos.module.CreateModuleResponseDto;
import com.scorm.elevate.entity.module.Module;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface ModuleMapper {

		@Mapping(target = "id",        ignore = true)
		@Mapping(target = "course",    ignore = true)
		@Mapping(target = "createdAt", ignore = true)
		@Mapping(target = "updatedAt", ignore = true)
		// Lessons are built in CourseService so each one can be given its parent
		// module; a mapped lesson would have a null back-reference and fail to save.
		@Mapping(target = "lessons",   ignore = true)
		Module toEntity(CreateModuleRequestDto dto);
		
		CreateModuleResponseDto toResponseDto(Module module);
}