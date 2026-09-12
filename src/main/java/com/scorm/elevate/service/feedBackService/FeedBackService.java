package com.scorm.elevate.service.feedBackService;
import com.scorm.elevate.dtos.feedback.FeedBackRequestDTO;
import com.scorm.elevate.dtos.feedback.FeedBackResponseDTO;
import com.scorm.elevate.entity.feedBack.FeedBack;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.feedBackMapper.FeedBackMapper;
import com.scorm.elevate.repository.feedbackRepository.FeedBackRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class FeedBackService {

	private final FeedBackRepository feedBackRepository;
	private final FeedBackMapper feedBackMapper;


	public FeedBackResponseDTO submitFeedback(FeedBackRequestDTO requestDTO) {
		
		log.info("Submitting feedback from email: {}", requestDTO.email());
		
		FeedBack feedback = feedBackMapper.toEntity(requestDTO);
		
		FeedBack savedFeedback = feedBackRepository.save(feedback);
		
		return feedBackMapper.toResponseDTO(savedFeedback);
	}
	

	@Transactional()
	public List<FeedBackResponseDTO> fetchAllFeedbacks() {
		
		log.info("Fetching all feedbacks");
		
		return feedBackRepository.findAll()
				       .stream()
				       .map(feedBackMapper::toResponseDTO)
				       .toList();
	}

	@Transactional()
	public FeedBackResponseDTO fetchFeedbackById(UUID id) {
		
		log.info("Fetching feedback with ID: {}", id);
		
		FeedBack feedback = feedBackRepository.findById(id)
				                    .orElseThrow(() ->
						                                 new NotFoundException("Feedback not found with ID: " + id));
		
		return feedBackMapper.toResponseDTO(feedback);
	}
	

	public FeedBackResponseDTO updateFeedback(UUID id, FeedBackRequestDTO requestDTO) {
		
		log.info("Updating feedback with ID: {}", id);
		
		FeedBack existingFeedback = feedBackRepository.findById(id)
				                            .orElseThrow(() ->
						                                         new NotFoundException("Feedback not found with ID: " + id));
		
		existingFeedback.setFullName(requestDTO.fullName());
		existingFeedback.setEmail(requestDTO.email());
		existingFeedback.setCourseId(requestDTO.courseId());
		existingFeedback.setCourseTitle(requestDTO.courseTitle());
		existingFeedback.setMessage(requestDTO.message());
		
		FeedBack updatedFeedback = feedBackRepository.save(existingFeedback);
		
		return feedBackMapper.toResponseDTO(updatedFeedback);
	}
	

	/**
	 * Marks a report dealt with, and says what was done.
	 *
	 * <p>The only action available on a report was to delete it, which loses the
	 * report and tells nobody anything. Keeping it with a resolution means the
	 * next person to hit the same broken video can see it has already been
	 * raised and what came of it.
	 */
	@Transactional
	public FeedBackResponseDTO resolveFeedback(UUID id, String resolution) {
		com.scorm.elevate.entity.feedBack.FeedBack feedback = feedBackRepository.findById(id)
				.orElseThrow(() -> new com.scorm.elevate.exception.notFoundException.NotFoundException(
						"Feedback not found with id: " + id));

		feedback.setStatus("RESOLVED");
		feedback.setResolution(resolution);
		feedback.setResolvedAt(java.time.Instant.now());

		return feedBackMapper.toResponseDTO(feedBackRepository.save(feedback));
	}

	/** Puts a report back in the queue, for something closed too early. */
	@Transactional
	public FeedBackResponseDTO reopenFeedback(UUID id) {
		com.scorm.elevate.entity.feedBack.FeedBack feedback = feedBackRepository.findById(id)
				.orElseThrow(() -> new com.scorm.elevate.exception.notFoundException.NotFoundException(
						"Feedback not found with id: " + id));

		feedback.setStatus("OPEN");
		feedback.setResolvedAt(null);

		return feedBackMapper.toResponseDTO(feedBackRepository.save(feedback));
	}

	@Transactional
	public void deleteFeedback(UUID id) {
		
		log.info("Deleting feedback with ID: {}", id);
		
		FeedBack feedback = feedBackRepository.findById(id)
				                    .orElseThrow(() ->
						                                 new NotFoundException("Feedback not found with ID: " + id));
		
		feedBackRepository.delete(feedback);
	}
	
	@Transactional()
	public long countAllFeedbacks() {
		
		log.info("Counting all feedbacks");
		
		return feedBackRepository.count();
	}
}
