package com.scorm.elevate.controller.xapiController;

import com.scorm.elevate.dtos.scormPackageFeatures.PackageFeaturesDto;
import com.scorm.elevate.service.scormPackageFeaturesService.ScormPackageFeaturesService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Per-package xAPI activity configuration.
 * <ul>
 *   <li>{@code GET /config} — public, called live by exported packages (registration-token auth).</li>
 *   <li>{@code GET/PUT /{id}/features} — admin, to view/edit a course's settings.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/${api.version}/xapi/packages")
@RequiredArgsConstructor
@CrossOrigin(
        origins = "*",
        allowedHeaders = "*",
        methods = { RequestMethod.GET, RequestMethod.PUT }
)
public class XapiPackageConfigController {

    private final ScormPackageFeaturesService scormPackageFeaturesService;

    @GetMapping("/config")
    public ResponseEntity<PackageFeaturesDto> config(
            @RequestParam UUID registration,
            @RequestParam(value = "token", required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken
    ) {
        String ingestToken = token != null && !token.isBlank() ? token : headerToken;
        return ResponseEntity.ok(scormPackageFeaturesService.getForRegistration(registration, ingestToken));
    }

    @GetMapping("/{scormContentId}/features")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
    public ResponseEntity<PackageFeaturesDto> getFeatures(@PathVariable UUID scormContentId) {
        return ResponseEntity.ok(scormPackageFeaturesService.getForContent(scormContentId));
    }

    @PutMapping("/{scormContentId}/features")
    @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
    public ResponseEntity<PackageFeaturesDto> setFeatures(
            @PathVariable UUID scormContentId,
            @RequestBody PackageFeaturesDto request
    ) {
        return ResponseEntity.ok(scormPackageFeaturesService.upsert(scormContentId, request));
    }
}
