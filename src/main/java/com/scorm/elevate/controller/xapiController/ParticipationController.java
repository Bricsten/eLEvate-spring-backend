package com.scorm.elevate.controller.xapiController;

import com.scorm.elevate.service.participationService.ParticipationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Public endpoint for the in-course participation activity. Authenticated by the
 * per-registration ingest token (the participation link carries it), so no account is needed.
 */
@RestController
@RequestMapping("/api/${api.version}/xapi/participation")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", allowedHeaders = "*", methods = { RequestMethod.POST })
public class ParticipationController {

    private final ParticipationService participationService;

    @PostMapping(value = "/submit", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> submit(
            @RequestParam UUID registration,
            @RequestParam(value = "token", required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken,
            @RequestParam(value = "learnerName", required = false) String learnerName,
            @RequestParam(value = "responseText", required = false) String responseText,
            @RequestPart(value = "file", required = false) MultipartFile file
    ) {
        String ingestToken = token != null && !token.isBlank() ? token : headerToken;
        participationService.submit(registration, ingestToken, learnerName, responseText, file);
        return ResponseEntity.accepted().build();
    }
}
