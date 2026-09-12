package com.scorm.elevate.repository.notificationPreferenceRepository;

import com.scorm.elevate.entity.notificationPreference.UserNotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface UserNotificationPreferenceRepository
		extends JpaRepository<UserNotificationPreference, UUID> {
}
