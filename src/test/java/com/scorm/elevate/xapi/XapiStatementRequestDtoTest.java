package com.scorm.elevate.xapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.apiStatementRequest.XapiStatementRequestDto;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that a real xAPI 1.0.3 statement (as emitted by the injected package tracker)
 * is parsed into the internal ingest DTO: content id from the activity IRI, registration
 * from context, verb from verb.id, and result fields from result.*.
 */
class XapiStatementRequestDtoTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode json(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    void parsesCompletionStatementFromRealXapiShape() {
        UUID contentId = UUID.fromString("8f3c0000-0000-4000-8000-000000000abc");
        UUID registrationId = UUID.fromString("11111111-0000-4000-8000-000000000001");
        String raw = """
                {
                  "id": "d6b3f0f0-0000-4000-8000-000000000010",
                  "actor": { "objectType": "Agent", "account": { "homePage": "https://lms.example.com", "name": "learner-99" } },
                  "verb": { "id": "http://adlnet.gov/expapi/verbs/completed", "display": { "en-US": "completed" } },
                  "object": { "objectType": "Activity", "id": "https://elevate.app/activities/courses/%s" },
                  "context": {
                    "registration": "%s",
                    "extensions": { "https://elevate.app/xapi/extensions/version": 3 }
                  },
                  "result": { "completion": true, "success": true, "score": { "scaled": 0.85 } },
                  "timestamp": "2026-07-17T16:00:00Z"
                }
                """.formatted(contentId, registrationId);

        XapiStatementRequestDto dto = XapiStatementRequestDto.fromJson(json(raw));

        assertThat(dto.statementId()).isEqualTo("d6b3f0f0-0000-4000-8000-000000000010");
        assertThat(dto.verb()).isEqualTo("http://adlnet.gov/expapi/verbs/completed");
        assertThat(dto.scormContentId()).isEqualTo(contentId);
        assertThat(dto.registrationId()).isEqualTo(registrationId);
        assertThat(dto.versionNumber()).isEqualTo(3);
        assertThat(dto.actorIdentifier()).isEqualTo("learner-99");
        assertThat(dto.completion()).isTrue();
        assertThat(dto.success()).isTrue();
        assertThat(dto.scoreScaled()).isEqualTo(0.85);
    }

    @Test
    void toleratesMalformedActivityIdWithoutThrowing() {
        String raw = """
                {
                  "actor": { "objectType": "Agent", "account": { "homePage": "https://lms.example.com", "name": "x" } },
                  "verb": { "id": "http://adlnet.gov/expapi/verbs/launched" },
                  "object": { "objectType": "Activity", "id": "not-a-uuid-tail" },
                  "context": { "registration": "not-a-uuid" }
                }
                """;
        XapiStatementRequestDto dto = XapiStatementRequestDto.fromJson(json(raw));
        assertThat(dto.scormContentId()).isNull();
        assertThat(dto.registrationId()).isNull();
        assertThat(dto.verb()).isEqualTo("http://adlnet.gov/expapi/verbs/launched");
    }
}
