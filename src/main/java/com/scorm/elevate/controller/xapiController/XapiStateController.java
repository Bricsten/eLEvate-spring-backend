package com.scorm.elevate.controller.xapiController;

import com.scorm.elevate.entity.xapiStateDocument.XapiStateDocument;
import com.scorm.elevate.service.xapiService.XapiStateService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * xAPI State API (activities/state). Lets exported SCORM packages persist and
 * restore resume data on the server, so a learner can continue on another device.
 * Authenticated with the per-registration ingest token (query param or header),
 * exactly like the statements ingest endpoint.
 */
@RestController
@RequestMapping("/api/${api.version}/xapi/activities")
@RequiredArgsConstructor
@CrossOrigin(
        origins = "*",
        allowedHeaders = "*",
        methods = { RequestMethod.GET, RequestMethod.PUT, RequestMethod.POST, RequestMethod.DELETE }
)
public class XapiStateController {

    private final XapiStateService xapiStateService;

    private String resolveToken(String token, String headerToken) {
        return token != null && !token.isBlank() ? token : headerToken;
    }

    /** Store (or replace) a state document. PUT and POST are both treated as upsert. */
    @RequestMapping(value = "/state", method = { RequestMethod.PUT, RequestMethod.POST })
    public ResponseEntity<Void> putState(
            @RequestParam String activityId,
            @RequestParam(required = false) String agent,
            @RequestParam UUID registration,
            @RequestParam String stateId,
            @RequestParam(required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken,
            HttpServletRequest request
    ) throws IOException {
        String body = request.getReader().lines().collect(Collectors.joining("\n"));
        xapiStateService.put(activityId, agent, registration, stateId, body,
                request.getContentType(), resolveToken(token, headerToken));
        return ResponseEntity.noContent().build();
    }

    /**
     * With stateId: returns that state document (200) or 404 if absent.
     * Without stateId: returns the array of stateIds for the activity/agent/registration.
     */
    @GetMapping("/state")
    public ResponseEntity<?> getState(
            @RequestParam String activityId,
            @RequestParam(required = false) String agent,
            @RequestParam UUID registration,
            @RequestParam(required = false) String stateId,
            @RequestParam(required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken
    ) {
        String resolvedToken = resolveToken(token, headerToken);
        if (stateId == null || stateId.isBlank()) {
            return ResponseEntity.ok(
                    xapiStateService.listStateIds(activityId, agent, registration, resolvedToken));
        }
        XapiStateDocument doc = xapiStateService.get(activityId, agent, registration, stateId, resolvedToken);
        if (doc == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, doc.getContentType())
                .body(doc.getDocument());
    }

    /** With stateId: deletes that document. Without: clears all state for the activity/agent/registration. */
    @DeleteMapping("/state")
    public ResponseEntity<Void> deleteState(
            @RequestParam String activityId,
            @RequestParam(required = false) String agent,
            @RequestParam UUID registration,
            @RequestParam(required = false) String stateId,
            @RequestParam(required = false) String token,
            @RequestHeader(value = "X-Registration-Token", required = false) String headerToken
    ) {
        xapiStateService.delete(activityId, agent, registration, stateId, resolveToken(token, headerToken));
        return ResponseEntity.noContent().build();
    }
}
