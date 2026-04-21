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
		
		@Column ( nullable = true )
		private String firstName;
		
		@Column ( nullable = true )
		private String lastName;
		
		@Column ( unique = true, nullable = false )
		private String email;
		
		@JsonIgnore
		@Column ( nullable = true )
		private String password;
		
		@Enumerated ( EnumType.STRING )
		@Column ( nullable = true )
		private UserRole role;
		
		@Column ( nullable = true )
		private boolean accountVerified = false;
		
		@Column ( nullable = true )
		private boolean accountActive = false;
		
		@Column ( nullable = true )
		private boolean accountBlocked = false;
		
		@JsonIgnore
		private String magicLinkToken;
		
		@JsonIgnore
		@Column(nullable = true)
		private Instant magicLinkExpirationDate;
		
		@JsonIgnore
		@Column ( nullable = true )
		private int failedLoginAttempts = 0;
		
		@JsonIgnore
		@Column(nullable = true)
		private Instant lastLoginAt;
		
		@JsonIgnore
		@Column(nullable = true)
		private String otpCode;
		
		@JsonIgnore
		@Column(nullable = true)
		private Instant otpExpirationDate;
		
		@JsonIgnore
		@Column(nullable = true)
		private Instant lockedUntil;

		@JsonIgnore
		@Column(nullable = true)
		private String invitationToken;
		
		@JsonIgnore
		@Column(nullable = true)
		private Instant invitationExpirationDate;
		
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
