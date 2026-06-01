package com.scorm.elevate.mappers.courseMapper;

import com.scorm.elevate.dtos.course.CreateCourseRequestDto;
import com.scorm.elevate.dtos.course.CreateCourseResponseDto;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.mappers.moduleMapper.ModuleMapper;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		unmappedTargetPolicy = ReportingPolicy.IGNORE,
		uses = { ModuleMapper.class }
)
public interface CourseMapper {

		@Mapping(target = "id",        ignore = true)
		@Mapping(target = "createdAt", ignore = true)
		@Mapping(target = "updatedAt", ignore = true)
		@Mapping(target = "teacher",   ignore = true)
		@Mapping(target = "thumbnail", ignore = true)
		@Mapping(target = "modules",   ignore = true)
		Course toEntity(CreateCourseRequestDto dto);
		
		@Mapping(target = "teacherId",   source = "teacher.id")
		@Mapping(
				target = "teacherName",
				expression = "java(course.getTeacher().getFirstName() + \" \" + course.getTeacher().getLastName())")
		@Mapping(target = "modules",     source = "modules")
		CreateCourseResponseDto toResponseDto(Course course);
}