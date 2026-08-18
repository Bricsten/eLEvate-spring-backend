package com.scorm.elevate.controller.xapiController;

import com.scorm.elevate.dtos.certificate.CertificateResponseDto;
import com.scorm.elevate.dtos.certificate.CertificateVerifyDto;
import com.scorm.elevate.dtos.certificate.ClaimInfoDto;
import com.scorm.elevate.dtos.certificate.ClaimLinkResponseDto;
import com.scorm.elevate.dtos.certificate.IssueExternalCertificateRequestDto;
import com.scorm.elevate.service.certificateService.ExternalCertificateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Public certificate flow for external learners (learners who complete a downloaded
 * package on another LMS). Authenticated by the per-registration ingest token (mint) or a
 * signed claim token (issue), so no eLEvate account is required.
 */
@RestController
@RequestMapping("/api/${api.version}/xapi/certificates")
@RequiredArgsConstructor
@CrossOrigin(
        origins = "*",
        allowedHeaders = "*",
        methods = { RequestMethod.GET, RequestMethod.POST }
)
public class XapiCertificateController {

    private final ExternalCertificateService externalCertificateService;

    /** Called by the package on completion → returns the claim URL to reveal on the button. */
    @PostMapping("/claim-link")
    public ResponseEntity<ClaimLinkResponseDto> claimLink(
            @RequestParam UUID registration,
            @RequestParam(value = "token", required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken
    ) {
        String ingestToken = token != null && !token.isBlank() ? token : headerToken;
        return ResponseEntity.ok(externalCertificateService.mintClaimLink(registration, ingestToken));
    }

    /** Prefill data for the claim page (course + date come from the server). */
    @GetMapping("/claim-info")
    public ResponseEntity<ClaimInfoDto> claimInfo(@RequestParam("token") String claimToken) {
        return ResponseEntity.ok(externalCertificateService.getClaimInfo(claimToken));
    }

    /** The learner submits their name → certificate is issued and `earned` is emitted. */
    @PostMapping("/issue")
    public ResponseEntity<CertificateResponseDto> issue(
            @Valid @RequestBody IssueExternalCertificateRequestDto request
    ) {
        return ResponseEntity.ok(externalCertificateService.issue(request.claimToken(), request.learnerName()));
    }

    /** Public verification of a certificate number. */
    @GetMapping("/verify/{certificateNumber}")
    public ResponseEntity<CertificateVerifyDto> verify(@PathVariable String certificateNumber) {
        return ResponseEntity.ok(externalCertificateService.verify(certificateNumber));
    }
}
