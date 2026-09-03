package com.scorm.elevate.controller.certificateController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.certificate.CertificateResponseDto;
import com.scorm.elevate.service.certificateService.CertificateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/${api.version}/learner/certificates")
@Tag(name = "Learner Certificate Endpoints", description = "Endpoints for learners to view their issued certificates")
@RequiredArgsConstructor
// Staff need this too: previewing as a learner keeps the reviewer's own role.
@PreAuthorize("hasAnyRole('STUDENT', 'ADMIN', 'SUPER_ADMIN', 'TEACHER')")
public class LearnerCertificateController {

    private final CertificateService certificateService;

    @GetMapping
    @Operation(summary = "Fetch learner certificates", description = "Returns certificates issued to the authenticated learner")
    public ResponseEntity<CustomSuccessResponseMessage<List<CertificateResponseDto>>> fetchMyCertificates() {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Learner certificates fetched successfully", HttpStatus.OK.value(), certificateService.listCertificatesForCurrentLearner())
        );
    }
}
