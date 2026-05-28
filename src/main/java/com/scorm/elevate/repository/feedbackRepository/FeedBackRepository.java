package com.scorm.elevate.repository.feedbackRepository;

import com.scorm.elevate.entity.feedBack.FeedBack;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FeedBackRepository extends JpaRepository < FeedBack, UUID > {

}
