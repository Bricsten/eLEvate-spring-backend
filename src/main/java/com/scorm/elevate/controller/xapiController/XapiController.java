package com.scorm.elevate.controller.xapiController;

import com.fasterxml.jackson.databind.JsonNode;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementQueryDto;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementsPagedResponseDto;
import com.scorm.elevate.dtos.xapiAnalytics.PackageQualityDto;
import com.scorm.elevate.dtos.xapiAnalytics.PackageQualitySummaryDto;
import com.scorm.elevate.service.xapiService.XapiAnalyticsService;
import com.scorm.elevate.service.xapiService.XapiService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/xapi")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", allowedHeaders = "*", methods = { RequestMethod.POST, RequestMethod.GET })
public class XapiController {

    private final XapiService xapiService;
    private final XapiAnalyticsService xapiAnalyticsService;

    /**
     * Public ingest endpoint for exported SCORM packages.
     * Auth is via per-registration token in query param (sendBeacon-safe) or header.
     */
    @PostMapping("/statements")
    public ResponseEntity<Void> receiveStatement(
            @RequestBody JsonNode rawStatement,
            @RequestParam(value = "token", required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken,
            HttpServletRequest request
    ) {
        String ingestToken = token != null && !token.isBlank() ? token : headerToken;
        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            origin = request.getHeader("Referer");
        }
        String rawJson = rawStatement.toString();

        xapiService.record(rawStatement, ingestToken, origin, rawJson);
        return ResponseEntity.accepted().build();
    }

    @GetMapping("/statements")
    public ResponseEntity<XapiStatementsPagedResponseDto> queryStatements(
            @RequestParam(required = false) UUID scormContentId,
            @RequestParam(required = false) UUID registrationId,
            @RequestParam(required = false) String verb,
            @RequestParam(required = false) String actorIdentifier,
            @RequestParam(required = false) Instant since,
            @RequestParam(required = false) Instant until,
            @RequestParam(defaultValue = "50") int limit,
            @RequestParam(defaultValue = "0") int offset
    ) {
        XapiStatementQueryDto query = new XapiStatementQueryDto(
                scormContentId, registrationId, verb, actorIdentifier,
                since, until, limit, offset
        );
        return ResponseEntity.ok(xapiService.queryStatements(query));
    }

    /** Package-quality analytics: completion/pass rate, lesson drop-off, and per-question correct %. */
    @GetMapping("/analytics/{scormContentId}/package-quality")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
    public ResponseEntity<PackageQualityDto> packageQuality(@PathVariable UUID scormContentId) {
        return ResponseEntity.ok(xapiAnalyticsService.getPackageQuality(scormContentId));
    }

    /** Cross-package overview of how every downloaded package is performing (weakest first). */
    @GetMapping("/analytics/packages")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
    public ResponseEntity<List<PackageQualitySummaryDto>> packagesQuality() {
        return ResponseEntity.ok(xapiAnalyticsService.getPackagesQuality());
    }
}
