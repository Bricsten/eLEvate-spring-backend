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
		Module toEntity(CreateModuleRequestDto dto);
		
		CreateModuleResponseDto toResponseDto(Module module);
}