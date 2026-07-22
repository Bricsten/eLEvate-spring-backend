package com.scorm.elevate.entity.user;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.enums.UserRole;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table (
		name = "users",
		uniqueConstraints = {
				@UniqueConstraint ( columnNames = "email", name = "uk_users_email" )
		},
		indexes = {
				@Index ( columnList = "email", name = "idx_users_email" ) ,
				@Index ( columnList = "role", name = "idx_users_role" )
		}
)
public class User  {

		@Id
		@GeneratedValue ( strategy = GenerationType.UUID )
		@Column ( updatable = false, nullable = true )
		private UUID id;
		
		private String firstName;
		
		private String lastName;
		
		@Column ( unique = true, nullable = false )
		private String email;
		
		@JsonIgnore
		private String password;
		
		@Enumerated ( EnumType.STRING )
		private UserRole role;
		
		private boolean accountVerified = false;
		
		private boolean accountActive = false;
		
		private boolean accountBlocked = false;
		
		@JsonIgnore
		@Column ( columnDefinition = "TEXT" )
		private String magicLinkToken;
		
		@JsonIgnore
		private Instant magicLinkExpirationDate;
		
		@JsonIgnore
		private int failedLoginAttempts = 0;
		
		@JsonIgnore
		private Instant lastLoginAt;
		
		@JsonIgnore
		private String otpCode;
		
		@JsonIgnore
		private Instant otpExpirationDate;
		
		@JsonIgnore
		private Instant lockedUntil;

		@JsonIgnore
		@Column ( columnDefinition = "TEXT" )
		private String invitationToken;
		
		@JsonIgnore
		private Instant invitationExpirationDate;

		@JsonIgnore
		@Column ( columnDefinition = "TEXT" )
		private String accessToken;

		@JsonIgnore
		@Column ( columnDefinition = "TEXT" )
		private String refreshToken;

		@JsonIgnore
		private Instant accessTokenExpirationDate;

		@JsonIgnore
		private Instant refreshTokenExpirationDate;

		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "student_id", foreignKey = @ForeignKey(name = "fk_reviews_student"))
		private User student;
		
		@Column ( updatable = false, nullable = true )
		private Instant createdAt;
		
		@Column ( nullable = true )
		private Instant updatedAt;
		
		
		@JsonIgnore
		@OneToMany(
				mappedBy = "teacher",
				fetch = FetchType.LAZY,
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@Builder.Default
		private List< Course > courses = new ArrayList<>();

		@JsonIgnore
		@Column ( columnDefinition = "TEXT" )
		private String invalidatedToken;
		
		@JsonIgnore
		private Instant invalidatedTokenExpiresAt;
		
		@PrePersist
		protected void onCreate ( ) {
			Instant now = Instant.now ( );
			this.createdAt = now;
			this.updatedAt = now;
			if ( this.role == null ) this.role = UserRole.STUDENT;
		}
		
		@PreUpdate
		protected void onUpdate ( ) {
			this.updatedAt = Instant.now ( );
		}
}

