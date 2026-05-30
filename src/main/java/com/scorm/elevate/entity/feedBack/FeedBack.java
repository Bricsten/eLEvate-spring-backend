package com.scorm.elevate.entity.feedBack;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "feedback")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedBack {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;
	
	private String fullName;
	
	private String email;

	@Column(name = "course_id")
	private String courseId;

	@Column(name = "course_title")
	private String courseTitle;
	
	@Column(columnDefinition = "TEXT")
	private String message;
	
	private Instant createdAt;
	
	private Instant updatedAt;
	
	@PrePersist
	protected void onCreate() {
		this.createdAt = Instant.now();
	}
	
	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
