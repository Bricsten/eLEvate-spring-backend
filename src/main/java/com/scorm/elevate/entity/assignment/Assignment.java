package com.scorm.elevate.entity.assignment;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(
		name = "assignments",
		indexes = {
				@Index(name = "idx_assignments_created_by", columnList = "created_by_id")
		}
)
public class Assignment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String title;

	@Column(columnDefinition = "TEXT")
	private String instructions;

	@Column(name = "due_date")
	private LocalDate dueDate;

	@Column(name = "created_by_id", nullable = false)
	private UUID createdById;

	/**
	 * The course this assignment belongs to, or null when it stands alone.
	 * Nullable so assignments created before assignments could live inside a
	 * course remain valid.
	 */
	@Column(name = "course_id")
	private UUID courseId;

	/**
	 * Position within the owning course's item sequence.
	 *
	 * <p>@Builder.Default is required: Lombok's builder ignores field
	 * initialisers, which would leave this null against a NOT NULL column.
	 */
	@Builder.Default
	@Column(name = "order_index", nullable = false)
	private Integer orderIndex = 0;

	/** JSON array of admin-provided attachments: [{name,key,mimeType}, ...] */
	@Column(name = "attachments_json", columnDefinition = "TEXT")
	private String attachmentsJson;

	@Column(name = "created_at", updatable = false, nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	protected void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
