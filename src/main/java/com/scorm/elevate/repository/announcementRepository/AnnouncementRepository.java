package com.scorm.elevate.repository.announcementRepository;

import com.scorm.elevate.entity.announcement.Announcement;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AnnouncementRepository extends JpaRepository<Announcement, UUID> {

	List<Announcement> findAllByOrderByCreatedAtDesc(Limit limit);
}
