package com.scorm.elevate.entity.scormContent;
import com.scorm.elevate.enums.*;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;
import com.scorm.elevate.enums.ContentVisibilityType;
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "scorm_content")
public class ScormContent {
   @Id
   @GeneratedValue(strategy = GenerationType.UUID)
   private UUID id;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String title;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String description;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private Integer packageVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "scorm_version", nullable = true)
	private ScormVersionType scormVersion;
   
   @Enumerated(EnumType.STRING)
   @Column(name = "category")
   private CategoryType category;
   
   @Enumerated(EnumType.STRING)
   private DifficultyType difficulty;

   @Column(nullable = false)
   private Long estimatedDuration;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String tags;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String uploadPackages; // Documents in PDF, EXCEL Format

   @Column(name = "package_size_bytes")
   private Long packageSizeBytes;

   @Column(name = "source_type", nullable = false)
   @Builder.Default
   private String sourceType = "IMPORT";

   @Column(name = "draft_id")
   private UUID draftId;

   @Column(columnDefinition = "TEXT")
   private String manifestIdentifier;
   
   @Column(columnDefinition = "TEXT")
   private String launchFile;

   @Column
   private Integer resourceCount;

   @Column(nullable = false, columnDefinition = "TEXT")
   private String authorName;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String organization;
   
   @Enumerated(EnumType.STRING)
   private LanguageType language;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String keywords;
   
   @Column(nullable = false, columnDefinition = "TEXT")
   private String thumbnail; // upload thumbnail image

   @Enumerated(EnumType.STRING)
   private ScormStatus status;

   @Enumerated(EnumType.STRING)
   @Column(nullable = false)
   @Builder.Default
   private ContentVisibilityType visibility = ContentVisibilityType.PRIVATE;
   
   @Column(nullable = false)
   private Instant createdAt;
   
   @Column(nullable = false)
   private Instant updatedAt;
   
   @PrePersist
   protected  void onCreate() {
	   Instant  now = Instant.now();
	   if (this.visibility == null) {
		   this.visibility = ContentVisibilityType.PRIVATE;
	   }
	   this.createdAt = now;
	   this.updatedAt = now;
   }
   
   @PreUpdate
   protected  void onUpdate() {
	   Instant  now = Instant.now();
	   this.updatedAt = now;
   }
   
}
