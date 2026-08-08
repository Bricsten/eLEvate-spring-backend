package com.scorm.elevate.service.xapiService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.scorm.elevate.entity.xapiStatement.XapiStatement;
import com.scorm.elevate.repository.xapiStatementRepository.XapiStatementRepository;
import com.scorm.elevate.service.lrsConfigurationService.XapiLrsForwarderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Emits xAPI statements from eLEvate itself (not from a downloaded package) — for
 * platform-side events such as a certificate being earned or a response submitted.
 * Stores the statement the same way the ingest endpoint does and forwards it to the LRS,
 * so these statements flow to Veracity and appear in analytics exactly like package ones.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class XapiEmitterService {

    private final XapiStatementRepository xapiStatementRepository;
    private final XapiLrsForwarderService xapiLrsForwarderService;
    private final ObjectMapper objectMapper;

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    /**
     * Builds, stores and forwards a single xAPI statement.
     *
     * @param verbIri        full verb IRI (e.g. http://adlnet.gov/expapi/verbs/earned)
     * @param verbDisplay    short verb name for the display map (e.g. "earned")
     * @param actorName      learner identifier / name for the actor account
     * @param objectId       item-level object id (null for a course-level statement)
     * @param objectName     human-readable name of the object (course/activity)
     */
    @Transactional
    public void emit(
            UUID scormContentId,
            Integer versionNumber,
            UUID registrationId,
            String verbIri,
            String verbDisplay,
            String actorName,
            String objectId,
            String objectName,
            Boolean success,
            Double scoreScaled,
            Boolean completion
    ) {
        String base = publicBaseUrl != null ? publicBaseUrl.trim().replaceAll("/+$", "") : "";
        String actor = actorName != null && !actorName.isBlank() ? actorName : "anonymous";
        String activityIri = base + "/activities/courses/" + scormContentId;
        String statementId = UUID.randomUUID().toString();

        String rawJson = buildRawStatement(
                statementId, base, activityIri, verbIri, verbDisplay, actor,
                objectName, success, scoreScaled, completion, registrationId);

        XapiStatement statement = XapiStatement.builder()
                .scormContentId(scormContentId)
                .versionNumber(versionNumber)
                .registrationId(registrationId)
                .verb(verbIri)
                .statementId(statementId)
                .actorIdentifier(actor)
                .completion(completion)
                .scoreScaled(scoreScaled)
                .success(success)
                .objectId(objectId)
                .objectName(objectName)
                .hostOrigin(base)
                .rawStatementJson(rawJson)
                .lrsDeliveryStatus("pending")
                .retryCount(0)
                .build();

        XapiStatement saved = xapiStatementRepository.save(statement);
        xapiLrsForwarderService.forwardStatementAsync(saved.getId());
        log.info("Emitted '{}' statement for content {} / registration {}", verbDisplay, scormContentId, registrationId);
    }

    private String buildRawStatement(
            String statementId, String base, String activityIri, String verbIri, String verbDisplay,
            String actor, String objectName, Boolean success, Double scoreScaled, Boolean completion,
            UUID registrationId
    ) {
        ObjectNode stmt = objectMapper.createObjectNode();
        stmt.put("id", statementId);

        ObjectNode actorNode = stmt.putObject("actor");
        actorNode.put("objectType", "Agent");
        ObjectNode account = actorNode.putObject("account");
        account.put("homePage", base.isBlank() ? "https://elevate.app" : base);
        account.put("name", actor);

        ObjectNode verbNode = stmt.putObject("verb");
        verbNode.put("id", verbIri);
        verbNode.putObject("display").put("en-US", verbDisplay);

        ObjectNode objectNode = stmt.putObject("object");
        objectNode.put("objectType", "Activity");
        objectNode.put("id", activityIri);
        if (objectName != null && !objectName.isBlank()) {
            objectNode.putObject("definition").putObject("name").put("en-US", objectName);
        }

        if (success != null || scoreScaled != null || completion != null) {
            ObjectNode result = stmt.putObject("result");
            if (success != null) result.put("success", success);
            if (completion != null) result.put("completion", completion);
            if (scoreScaled != null) result.putObject("score").put("scaled", scoreScaled);
        }

        ObjectNode context = stmt.putObject("context");
        if (registrationId != null) context.put("registration", registrationId.toString());

        stmt.put("timestamp", Instant.now().toString());
        return stmt.toString();
    }
}
