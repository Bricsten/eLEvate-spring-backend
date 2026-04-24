package com.scorm.elevate.repository.reviewRepository;
import com.scorm.elevate.entity.review.Review;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID>,
		                                          JpaSpecificationExecutor<Review> {}