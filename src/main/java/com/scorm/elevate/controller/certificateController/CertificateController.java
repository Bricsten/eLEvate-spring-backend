package com.scorm.elevate.controller.certificateController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.certificate.CertificateResponseDto;
import com.scorm.elevate.dtos.certificate.RevokeCertificateRequestDto;
import com.scorm.elevate.dtos.certificate.CertificateTemplateResponseDto;
import com.scorm.elevate.dtos.certificate.CreateCertificateRequestDto;
import com.scorm.elevate.dtos.certificate.UpdateCertificateRequestDto;
import com.scorm.elevate.dtos.certificate.UpdateCertificateTemplateRequestDto;
import com.scorm.elevate.service.certificateService.CertificateCompletionBackfillService;
import com.scorm.elevate.service.certificateService.CertificateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/certificates")
@Tag(name = "Certificate Management Endpoints", description = "Endpoints for managing certificate templates and issued certificates")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class CertificateController {

    private final CertificateService certificateService;
    private final CertificateCompletionBackfillService certificateCompletionBackfillService;

    @GetMapping("/templates")
    @Operation(summary = "Fetch all certificate templates", description = "Returns all configured certificate templates")
    public ResponseEntity<CustomSuccessResponseMessage<List<CertificateTemplateResponseDto>>> fetchTemplates() {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Certificate templates fetched successfully", HttpStatus.OK.value(), certificateService.listTemplates())
        );
    }

    @GetMapping("/templates/{templateKey}")
    @Operation(summary = "Fetch a certificate template by key", description = "Returns a single template definition")
    public ResponseEntity<CustomSuccessResponseMessage<CertificateTemplateResponseDto>> fetchTemplateByKey(
            @PathVariable String templateKey
    ) {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Certificate template fetched successfully", HttpStatus.OK.value(), certificateService.fetchTemplateByKey(templateKey))
        );
    }

    @PutMapping("/templates/{templateKey}")
    @Operation(summary = "Update a certificate template", description = "Updates certificate template metadata")
    public ResponseEntity<CustomSuccessResponseMessage<CertificateTemplateResponseDto>> updateTemplate(
            @PathVariable String templateKey,
            @Valid @RequestBody UpdateCertificateTemplateRequestDto request
    ) {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Certificate template updated successfully", HttpStatus.OK.value(), certificateService.updateTemplate(templateKey, request))
        );
    }

    @GetMapping
    @Operation(summary = "Fetch all certificates", description = "Returns all issued certificates")
    public ResponseEntity<CustomSuccessResponseMessage<List<CertificateResponseDto>>> fetchAllCertificates() {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Certificates fetched successfully", HttpStatus.OK.value(), certificateService.listCertificates())
        );
    }

    @GetMapping("/{id}")
    @Operation(summary = "Fetch a certificate by ID", description = "Returns a single certificate record")
    public ResponseEntity<CustomSuccessResponseMessage<CertificateResponseDto>> fetchCertificateById(
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Certificate fetched successfully", HttpStatus.OK.value(), certificateService.fetchCertificateById(id))
        );
    }

    @PostMapping
    @Operation(summary = "Create a certificate", description = "Creates a certificate record from a template and recipient name")
    public ResponseEntity<CustomSuccessResponseMessage<CertificateResponseDto>> createCertificate(
            @Valid @RequestBody CreateCertificateRequestDto request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                new CustomSuccessResponseMessage<>(
                        "Certificate created successfully",
                        HttpStatus.CREATED.value(), certificateService.createCertificate(request))
        );
    }

    @PatchMapping("/{id}")
    @Operation(summary = "Update a certificate", description = "Updates the recipient name, course name, issue date, or template")
    public ResponseEntity<CustomSuccessResponseMessage<CertificateResponseDto>> updateCertificate(
            @PathVariable UUID id,
            @RequestBody UpdateCertificateRequestDto request
    ) {
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>(
                        "Certificate updated successfully",
                        HttpStatus.OK.value(),
                        certificateService.updateCertificate(id, request))
        );
    }

    @PatchMapping("/{id}/revoke")
    @Operation(
            summary = "Withdraw a certificate",
            description = """
                    Marks it revoked without destroying the record, so the public
                    verification URL reports the number as revoked with the reason.
                    Deleting it instead makes the number read as unknown, which is
                    indistinguishable from a typo and leaves no proof it existed.
                    """
    )
    public ResponseEntity<CustomSuccessResponseMessage<CertificateResponseDto>> revokeCertificate(
            @PathVariable UUID id,
            @Valid @RequestBody RevokeCertificateRequestDto request
    ) {
        return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
                "Certificate revoked", HttpStatus.OK.value(), certificateService.revoke(id, request.reason())
        ));
    }

    @PatchMapping("/{id}/restore")
    @Operation(summary = "Restore a revoked certificate", description = "For one withdrawn in error.")
    public ResponseEntity<CustomSuccessResponseMessage<CertificateResponseDto>> restoreCertificate(
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
                "Certificate restored", HttpStatus.OK.value(), certificateService.restore(id)
        ));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a certificate", description = "Deletes a certificate record")
    public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteCertificate(
            @PathVariable UUID id
    ) {
        certificateService.deleteCertificate(id);
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>("Certificate deleted successfully", HttpStatus.OK.value(), null)
        );
    }

    @PostMapping("/backfill-completions")
    @Operation(summary = "Backfill certificates from completed courses", description = "Scans completed course assignments and SCORM sessions and issues missing certificates")
    public ResponseEntity<CustomSuccessResponseMessage<String>> backfillCompletedCertificates() {
        CertificateCompletionBackfillService.BackfillSummary summary = certificateCompletionBackfillService.backfillMissingCertificates();
        String message = "Backfill completed: " + summary.nativeCourseCertificates() + " native certificate(s), "
                + summary.scormCertificates() + " SCORM certificate(s)";
        return ResponseEntity.ok(
                new CustomSuccessResponseMessage<>(message, HttpStatus.OK.value(), message)
        );
    }
}
