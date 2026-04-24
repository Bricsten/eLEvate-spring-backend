package com.scorm.elevate.mappers.profileMapper;

import com.scorm.elevate.dtos.profile.CreateStaffMemberProfileRequestDto;
import com.scorm.elevate.dtos.profile.CreateStaffMemberProfileResponseDto;
import com.scorm.elevate.dtos.profile.CreateStudentProfileRequestDto;
import com.scorm.elevate.dtos.profile.CreateStudentProfileResponseDto;
import com.scorm.elevate.entity.profile.Profile;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE
)
public interface ProfileMapper {
	
	// ─── Staff ──────────────────────────────────────────────────────────────────
	
	@Mapping(target = "id",        ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	Profile toEntity(CreateStaffMemberProfileRequestDto dto);
	
	CreateStaffMemberProfileResponseDto toStaffResponseDto(Profile profile);
	
	// ─── Student ─────────────────────────────────────────────────────────────────
	
	@Mapping(target = "id",        ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	Profile toEntity(CreateStudentProfileRequestDto dto);
	
	CreateStudentProfileResponseDto toStudentResponseDto(Profile profile);
}