package com.scorm.elevate.controller.lrsConfigurationController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.lrsConfiguration.LrsConfigurationRequestDto;
import com.scorm.elevate.dtos.lrsConfiguration.LrsConfigurationResponseDto;
import com.scorm.elevate.dtos.lrsConfiguration.LrsTestConnectionResponseDto;
import com.scorm.elevate.dtos.lrsConfiguration.XapiAnalyticsSummaryDto;
import com.scorm.elevate.service.lrsConfigurationService.LrsConfigurationService;
import com.scorm.elevate.service.xapiService.XapiAnalyticsService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/${api.version}/xapi/lrs")
@RequiredArgsConstructor
public class LrsConfigurationController {

    private final LrsConfigurationService lrsConfigurationService;
    private final XapiAnalyticsService xapiAnalyticsService;

    @GetMapping("/config")
    public ResponseEntity<CustomSuccessResponseMessage<LrsConfigurationResponseDto>> getConfiguration() {
        LrsConfigurationResponseDto config = lrsConfigurationService.getConfiguration();
        return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
                config != null ? "LRS configuration retrieved" : "No LRS configuration found",
                200,
                config
        ));
    }

    @PutMapping("/config")
    public ResponseEntity<CustomSuccessResponseMessage<LrsConfigurationResponseDto>> upsertConfiguration(
            @Valid @RequestBody LrsConfigurationRequestDto request
    ) {
        LrsConfigurationResponseDto config = lrsConfigurationService.upsertConfiguration(request);
        return ResponseEntity.ok(new CustomSuccessResponseMessage<>("LRS configuration saved", 200, config));
    }

    @PostMapping("/test")
    public ResponseEntity<CustomSuccessResponseMessage<LrsTestConnectionResponseDto>> testConnection(
            @Valid @RequestBody LrsConfigurationRequestDto request
    ) {
        LrsTestConnectionResponseDto result = lrsConfigurationService.testConnection(request);
        return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
                result.success() ? "LRS connection successful" : "LRS connection failed",
                result.success() ? 200 : 502,
                result
        ));
    }

    @GetMapping("/analytics/summary")
    public ResponseEntity<CustomSuccessResponseMessage<XapiAnalyticsSummaryDto>> getAnalyticsSummary() {
        return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
                "xAPI analytics summary retrieved",
                200,
                xapiAnalyticsService.getSummary()
        ));
    }
}
