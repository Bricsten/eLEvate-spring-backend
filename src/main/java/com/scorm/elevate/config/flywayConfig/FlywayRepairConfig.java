package com.scorm.elevate.config.flywayConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.flyway.FlywayMigrationStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

@Slf4j
@Configuration
@Profile("dev")
public class FlywayRepairConfig {

@Bean
public FlywayMigrationStrategy repairThenMigrate() {
	return flyway -> {
		try {
			log.info("Attempting Flyway migration...");
			flyway.migrate();
		} catch (Exception e) {
			log.warn("Flyway migration failed: {}. Attempting repair...", e.getMessage());
			flyway.repair();
			log.info("Flyway repair completed. Retrying migration...");
			flyway.migrate();
		}
	};
}
}