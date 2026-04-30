package com.scorm.elevate.service.profileService;
import com.scorm.elevate.config.cloudinaryConfig.CloudinaryConfig;
import com.scorm.elevate.dtos.profile.*;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.enums.GenderType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.profileMapper.ProfileMapper;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.utils.profileSpecification.ProfileSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class ProfileService {

		private final ProfileRepository    profileRepository;
		private final ProfileMapper        profileMapper;
		private final CloudinaryConfig     cloudinaryConfig;
		
		// ─── Student ─────────────────────────────────────────────────────────────────
		
		@Transactional
		public CreateStudentProfileResponseDto createStudentProfile(
				CreateStudentProfileRequestDto dto,
				MultipartFile image
		) {
			if (profileRepository.existsByEmail(dto.email())) {
				throw new BadRequestException("A profile with email " + dto.email() + " already exists");
			}
			
			Profile profile = profileMapper.toEntity(dto);
			
			if (image != null && !image.isEmpty()) {
				String imageUrl = cloudinaryConfig.uploadProfilePicture(image, UUID.randomUUID());
				profile.setImageURL(imageUrl);
			}
			
			Profile saved = profileRepository.save(profile);
			log.info("Created student profile with id={}", saved.getId());
			return profileMapper.toStudentResponseDto(saved);
		}
		
		@Transactional(readOnly = true)
		public Page<CreateStudentProfileResponseDto> fetchStudentProfiles(Pageable pageable) {
			return profileRepository.findAll(pageable)
					       .map(profileMapper::toStudentResponseDto);
		}
		
		@Transactional
		public CreateStudentProfileResponseDto updateStudentProfile(
				UUID id,
				CreateStudentProfileRequestDto dto,
				MultipartFile image
		) {
			Profile profile = findProfileById(id);
			
			if (dto.email() != null && !dto.email().equals(profile.getEmail())
					    && profileRepository.existsByEmail(dto.email())) {
				throw new BadRequestException("Email " + dto.email() + " is already taken");
			}
			
			profileMapper.toEntity(dto);
			updateProfileFields(profile, dto);
			
			if (image != null && !image.isEmpty()) {
				if (profile.getImageURL() != null) {
					cloudinaryConfig.deleteByUrl(profile.getImageURL());
				}
				String imageUrl = cloudinaryConfig.uploadProfilePicture(image, id);
				profile.setImageURL(imageUrl);
			}
			
			Profile updated = profileRepository.save(profile);
			log.info("Updated student profile with id={}", id);
			return profileMapper.toStudentResponseDto(updated);
		}
		
		@Transactional
		public void deleteStudentProfile(UUID id) {
			Profile profile = findProfileById(id);
			
			if (profile.getImageURL() != null) {
				cloudinaryConfig.deleteByUrl(profile.getImageURL());
			}
			
			profileRepository.delete(profile);
			log.info("Deleted student profile with id={}", id);
		}
		
		@Transactional(readOnly = true)
		public long countStudentProfiles() {
			return profileRepository.count();
		}
		
		@Transactional(readOnly = true)
		public Page<CreateStudentProfileResponseDto> searchStudentProfiles(
				String keyword,
				String fullName,
				String email,
				String city,
				String country,
				String postalCode,
				GenderType gender,
				String phone,
				Pageable pageable
		) {
			Specification<Profile> spec = ProfileSpecification.withKeywordAndFilters(
					keyword, fullName, email, city, country, postalCode, gender, phone
			);
			return profileRepository.findAll(spec, pageable)
					       .map(profileMapper::toStudentResponseDto);
		}
		
		// ─── Staff ───────────────────────────────────────────────────────────────────
		
		@Transactional
		public CreateStaffMemberProfileResponseDto createStaffProfile(
				CreateStaffMemberProfileRequestDto dto,
				MultipartFile image
		) {
			if (profileRepository.existsByEmail(dto.email())) {
				throw new BadRequestException("A profile with email " + dto.email() + " already exists");
			}
			
			Profile profile = profileMapper.toEntity(dto);
			
			if (image != null && !image.isEmpty()) {
				String imageUrl = cloudinaryConfig.uploadProfilePicture(image, UUID.randomUUID());
				profile.setImageURL(imageUrl);
			}
			
			Profile saved = profileRepository.save(profile);
			log.info("Created staff profile with id={}", saved.getId());
			return profileMapper.toStaffResponseDto(saved);
		}
		
		@Transactional(readOnly = true)
		public Page<CreateStaffMemberProfileResponseDto> fetchStaffProfiles(Pageable pageable) {
			return profileRepository.findAll(pageable)
					       .map(profileMapper::toStaffResponseDto);
		}
		
		@Transactional
		public CreateStaffMemberProfileResponseDto updateStaffProfile(
				UUID id,
				CreateStaffMemberProfileRequestDto dto,
				MultipartFile image
		) {
			Profile profile = findProfileById(id);
			
			if (dto.email() != null && !dto.email().equals(profile.getEmail())
					    && profileRepository.existsByEmail(dto.email())) {
				throw new BadRequestException("Email " + dto.email() + " is already taken");
			}
			
			updateStaffFields(profile, dto);
			
			if (image != null && !image.isEmpty()) {
				if (profile.getImageURL() != null) {
					cloudinaryConfig.deleteByUrl(profile.getImageURL());
				}
				String imageUrl = cloudinaryConfig.uploadProfilePicture(image, id);
				profile.setImageURL(imageUrl);
			}
			
			Profile updated = profileRepository.save(profile);
			log.info("Updated staff profile with id={}", id);
			return profileMapper.toStaffResponseDto(updated);
		}
		
		@Transactional
		public void deleteStaffProfile(UUID id) {
			Profile profile = findProfileById(id);
			
			if (profile.getImageURL() != null) {
				cloudinaryConfig.deleteByUrl(profile.getImageURL());
			}
			
			profileRepository.delete(profile);
			log.info("Deleted staff profile with id={}", id);
		}
		
		@Transactional(readOnly = true)
		public long countStaffProfiles() {
			return profileRepository.count();
		}
		
		@Transactional(readOnly = true)
		public Page<CreateStaffMemberProfileResponseDto> searchStaffProfiles(
				String keyword,
				String fullName,
				String email,
				String city,
				String country,
				String postalCode,
				GenderType gender,
				String phone,
				Pageable pageable
		) {
			Specification<Profile> spec = ProfileSpecification.withKeywordAndFilters(
					keyword, fullName, email, city, country, postalCode, gender, phone
			);
			return profileRepository.findAll(spec, pageable)
					       .map(profileMapper::toStaffResponseDto);
		}
		
		// ─── Helpers ─────────────────────────────────────────────────────────────────
		
		private Profile findProfileById(UUID id) {
			return profileRepository.findById(id)
					       .orElseThrow(() -> new NotFoundException ("Profile not found with id: " + id));
		}
		
		private void updateProfileFields(Profile profile, CreateStudentProfileRequestDto dto) {
			if (dto.fullName()                != null) profile.setFullName(dto.fullName());
			if (dto.email()                   != null) profile.setEmail(dto.email());
			if (dto.address()                 != null) profile.setAddress(dto.address());
			if (dto.phoneNumber()             != null) profile.setPhoneNumber(dto.phoneNumber());
			if (dto.parentContactName()       != null) profile.setParentContactName(dto.parentContactName());
			if (dto.parentContactEmail()      != null) profile.setParentContactEmail(dto.parentContactEmail());
			if (dto.parentContactPhoneNumber()!= null) profile.setParentContactPhoneNumber(dto.parentContactPhoneNumber());
			if (dto.gender()                  != null) profile.setGender(dto.gender());
			if (dto.description()             != null) profile.setDescription(dto.description());
			if (dto.hobbies()                 != null) profile.setHobbies(dto.hobbies());
			if (dto.skills()                  != null) profile.setSkills(dto.skills());
			if (dto.certifications()          != null) profile.setCertifications(dto.certifications());
			if (dto.allergies()               != null) profile.setAllergies(dto.allergies());
			if (dto.postalCode()              != null) profile.setPostalCode(dto.postalCode());
			if (dto.city()                    != null) profile.setCity(dto.city());
			if (dto.country()                 != null) profile.setCountry(dto.country());
		}
		
		private void updateStaffFields(Profile profile, CreateStaffMemberProfileRequestDto dto) {
			if (dto.fullName()    != null) profile.setFullName(dto.fullName());
			if (dto.email()       != null) profile.setEmail(dto.email());
			if (dto.address()     != null) profile.setAddress(dto.address());
			if (dto.phoneNumber() != null) profile.setPhoneNumber(dto.phoneNumber());
			if (dto.gender()      != null) profile.setGender(dto.gender());
			if (dto.description() != null) profile.setDescription(dto.description());
			if (dto.hobbies()     != null) profile.setHobbies(dto.hobbies());
			if (dto.skills()      != null) profile.setSkills(dto.skills());
			if (dto.certifications() != null) profile.setCertifications(dto.certifications());
			if (dto.allergies()   != null) profile.setAllergies(dto.allergies());
			if (dto.postalCode()  != null) profile.setPostalCode(dto.postalCode());
			if (dto.city()        != null) profile.setCity(dto.city());
			if (dto.country()     != null) profile.setCountry(dto.country());
		}
}