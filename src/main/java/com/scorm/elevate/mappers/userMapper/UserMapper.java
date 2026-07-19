package com.scorm.elevate.mappers.userMapper;
import com.scorm.elevate.dtos.auth.LoginResponseDto;
import com.scorm.elevate.dtos.auth.RegistrationRequestDto;
import com.scorm.elevate.dtos.auth.RegistrationResponseDto;
import com.scorm.elevate.dtos.auth.StudentResponseDto;
import com.scorm.elevate.entity.user.User;
import org.mapstruct.*;
@Mapper (
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		unmappedTargetPolicy = ReportingPolicy.IGNORE
)
public interface UserMapper {

			@Mapping (target = "id", ignore = true)
			@Mapping(target = "password", ignore = true)
			@Mapping(target = "accountVerified", constant = "false")
			@Mapping(target = "accountActive", constant = "false")
			@Mapping(target = "accountBlocked", constant = "false")
			@Mapping(target = "failedLoginAttempts", constant = "0")
			@Mapping (target = "otpCode", ignore = true)
			@Mapping(target = "role",    ignore = true)
			@Mapping (target = "otpExpirationDate", ignore = true)
			@Mapping(target = "magicLinkToken", ignore = true)
			@Mapping(target = "magicLinkExpirationDate", ignore = true)
			@Mapping(target = "lastLoginAt", ignore = true)
			@Mapping(target = "lockedUntil", ignore = true)
			@Mapping(target = "createdAt", ignore = true)
			@Mapping(target = "updatedAt", ignore = true)
			@Mapping(target = "invitationToken", ignore = true)
			@Mapping(target = "invitationExpirationDate", ignore = true)
			@Mapping(target = "accessToken", ignore = true)
			@Mapping(target = "refreshToken", ignore = true)
			@Mapping(target = "accessTokenExpirationDate", ignore = true)
			@Mapping(target = "refreshTokenExpirationDate", ignore = true)
			User toEntity( RegistrationRequestDto request);
			
			RegistrationResponseDto toRegistrationResponseDto( User user);
			
			LoginResponseDto toLoginResponseDto( User user);
			
			StudentResponseDto toStudentResponseDto( User user);
			
			@BeanMapping (nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
			@Mapping(target = "id", ignore = true)
			@Mapping(target = "password", ignore = true)
			@Mapping(target = "createdAt", ignore = true)
			@Mapping(target = "updatedAt", ignore = true)
			@Mapping(target = "accessToken", ignore = true)
			@Mapping(target = "refreshToken", ignore = true)
			@Mapping(target = "accessTokenExpirationDate", ignore = true)
			@Mapping(target = "refreshTokenExpirationDate", ignore = true)
			void updateEntityFromDto(RegistrationRequestDto request, @MappingTarget User user);
}
