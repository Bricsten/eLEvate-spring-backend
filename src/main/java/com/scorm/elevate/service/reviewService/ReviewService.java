package com.scorm.elevate.service.reviewService;

import com.scorm.elevate.config.cloudinaryConfig.CloudinaryConfig;
import com.scorm.elevate.dtos.review.CreateReviewRequestDto;
import com.scorm.elevate.dtos.review.CreateReviewResponseDto;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.review.Review;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.reviewMapper.ReviewMapper;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.reviewRepository.ReviewRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.utils.searchReviewSpecification.SearchReviewSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ReviewService {

		private final ReviewMapper          reviewMapper;
		private final ReviewRepository      reviewRepository;
		private final UserRepository        userRepository;
		private final CloudinaryConfig      cloudinaryConfig;
        private final CourseRepository courseRepository;


		public CreateReviewResponseDto createReview(
				CreateReviewRequestDto dto,
				MultipartFile image
		) {
			User student = userRepository.findById(dto.studentId())
					               .orElseThrow(() -> new NotFoundException(
							               "Student not found with id: " + dto.studentId()));
			
			Course course = courseRepository.findById(dto.courseId())
					                .orElseThrow(() -> new NotFoundException(
							                "Course not found with id: " + dto.courseId()));
			
			Review review = reviewMapper.toEntity(dto);
			review.setStudent(student);
			review.setCourse(course);
			
			if (image != null && !image.isEmpty()) {
				String imageUrl = cloudinaryConfig.uploadProfilePicture(image, UUID.randomUUID());
				review.setImageURL(imageUrl);
			}
			
			Review saved = reviewRepository.save(review);
			log.info("Created review with id={} for studentId={}", saved.getId(), dto.studentId());
			return reviewMapper.toResponseDto(saved);
		}
		
		@Transactional(readOnly = true)
		public Page<CreateReviewResponseDto> fetchReviews(Pageable pageable) {
			return reviewRepository.findAll(pageable)
					       .map(reviewMapper::toResponseDto);
		}
		
		@Transactional(readOnly = true)
		public CreateReviewResponseDto fetchReview(UUID id) {
			Review review = findReviewById(id);
			return reviewMapper.toResponseDto(review);
		}
		
		
		public CreateReviewResponseDto updateReview(
				UUID id,
				CreateReviewRequestDto dto,
				MultipartFile image
		) {
			Review review = findReviewById(id);
			
			if (dto.description() != null)  review.setDescription(dto.description());
			if (dto.rating()      != null)  review.setRating(dto.rating());
			
			if (image != null && !image.isEmpty()) {
				if (review.getImageURL() != null) {
					cloudinaryConfig.deleteByUrl(review.getImageURL());
				}
				String newImageUrl = cloudinaryConfig.uploadProfilePicture(image, UUID.randomUUID());
				review.setImageURL(newImageUrl);
			}
			
			Review updated = reviewRepository.save(review);
			log.info("Updated review with id={}", id);
			return reviewMapper.toResponseDto(updated);
		}
		
		public void deleteReview(UUID id) {
			Review review = findReviewById(id);
			
			if (review.getImageURL() != null) {
				cloudinaryConfig.deleteByUrl(review.getImageURL());
			}
			
			reviewRepository.delete(review);
			log.info("Deleted review with id={}", id);
		}
		
		
		@Transactional(readOnly = true)
		public long countTotalNumberOfReviews() {
			return reviewRepository.count();
		}
		
		@Transactional(readOnly = true)
		public Page<CreateReviewResponseDto> searchReviews(
				UUID    studentId,
				Integer rating,
				Integer minRating,
				Integer maxRating,
				String  keyword,
				Instant from,
				Instant to,
				Boolean hasImage,
				Pageable pageable
		) {
			Specification<Review> spec = SearchReviewSpecification.buildFilter(
					studentId, rating, minRating, maxRating,
					keyword, from, to, hasImage
			);
			return reviewRepository.findAll(spec, pageable)
					       .map(reviewMapper::toResponseDto);
		}
		
		private Review findReviewById(UUID id) {
			return reviewRepository.findById(id)
					       .orElseThrow(() -> new NotFoundException(
							       "Review not found with id: " + id));
		}
}