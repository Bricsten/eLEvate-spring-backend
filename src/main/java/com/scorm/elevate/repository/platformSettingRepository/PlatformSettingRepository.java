package com.scorm.elevate.repository.platformSettingRepository;
import com.scorm.elevate.entity.platformSetting.PlatformSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, String> {
}
