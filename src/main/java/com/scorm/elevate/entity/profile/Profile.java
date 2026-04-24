package com.scorm.elevate.entity.profile;

import com.scorm.elevate.enums.GenderType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity(name = "profile")
@Table(name = "profiles")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Profile {
		
		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		private UUID id;

        @Column(name = "image_url")
		private String imageURL;
		
		private String fullName;
		
		@Column(unique = true)
		private String email;
		
		private String address;
		
		private String phoneNumber;
		
		private String parentContactName;
		
		private String parentContactEmail;
		
		private String parentContactPhoneNumber;
		
		@Column(columnDefinition = "TEXT")
		private String description;
		
		@Enumerated(EnumType.STRING)
		private GenderType gender;
		
		@ElementCollection
		@CollectionTable(name = "profile_hobbies", joinColumns = @JoinColumn(name = "profile_id"))
		@Column(name = "hobby")
		private List<String> hobbies;
		
		@ElementCollection
		@CollectionTable(name = "profile_skills", joinColumns = @JoinColumn(name = "profile_id"))
		@Column(name = "skill")
		private List<String> skills;
		
		@ElementCollection
		@CollectionTable(name = "profile_certifications", joinColumns = @JoinColumn(name = "profile_id"))
		@Column(name = "certification")
		private List<String> certifications;
		
		private String allergies;
		
		private String postalCode;
		
		private String city;
		
		private String country;
		
		private Instant createdAt;
		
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