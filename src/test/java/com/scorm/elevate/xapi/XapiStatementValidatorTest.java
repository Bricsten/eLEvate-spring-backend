package com.scorm.elevate.xapi;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.utils.xapiValidation.XapiStatementValidator;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure unit tests for the xAPI 1.0.3 statement validator. No Spring context or database
 * required, so these run in any environment.
 */
class XapiStatementValidatorTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final XapiStatementValidator validator = new XapiStatementValidator();

    private JsonNode json(String raw) {
        try {
            return mapper.readTree(raw);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static final String VALID_STATEMENT = """
            {
              "id": "d6b3f0f0-0000-4000-8000-000000000001",
              "actor": {
                "objectType": "Agent",
                "account": { "homePage": "https://external-lms.example.com", "name": "learner-123" }
              },
              "verb": { "id": "http://adlnet.gov/expapi/verbs/launched", "display": { "en-US": "launched" } },
              "object": {
                "objectType": "Activity",
                "id": "https://elevate.app/activities/courses/8f3c0000-0000-4000-8000-000000000abc"
              },
              "context": { "registration": "11111111-0000-4000-8000-000000000001" },
              "timestamp": "2026-07-17T15:00:00Z"
            }
            """;

    @Test
    void acceptsWellFormedStatement() {
        XapiStatementValidator.ValidationResult result = validator.validate(json(VALID_STATEMENT));
        assertThat(result.isValid()).isTrue();
        assertThat(result.errors()).isEmpty();
    }

    @Test
    void rejectsNullStatement() {
        XapiStatementValidator.ValidationResult result = validator.validate(null);
        assertThat(result.isValid()).isFalse();
        assertThat(result.errors()).isNotEmpty();
    }

    @Test
    void rejectsMissingRequiredFields() {
        XapiStatementValidator.ValidationResult result = validator.validate(json("{}"));
        assertThat(result.isValid()).isFalse();
        assertThat(result.errors())
                .anySatisfy(e -> assertThat(e).contains("actor"))
                .anySatisfy(e -> assertThat(e).contains("verb"))
                .anySatisfy(e -> assertThat(e).contains("object"));
    }

    @Test
    void rejectsNonIriVerbId() {
        String bad = VALID_STATEMENT.replace("http://adlnet.gov/expapi/verbs/launched", "launched");
        XapiStatementValidator.ValidationResult result = validator.validate(json(bad));
        assertThat(result.isValid()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("verb.id"));
    }

    @Test
    void rejectsScaledScoreOutOfRange() {
        String bad = VALID_STATEMENT.replace(
                "\"timestamp\": \"2026-07-17T15:00:00Z\"",
                "\"timestamp\": \"2026-07-17T15:00:00Z\", \"result\": { \"score\": { \"scaled\": 4.2 } }");
        XapiStatementValidator.ValidationResult result = validator.validate(json(bad));
        assertThat(result.isValid()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("scaled"));
    }

    @Test
    void rejectsActorWithoutInverseFunctionalIdentifier() {
        String bad = """
                {
                  "actor": { "objectType": "Agent" },
                  "verb": { "id": "http://adlnet.gov/expapi/verbs/launched" },
                  "object": { "objectType": "Activity", "id": "https://elevate.app/activities/courses/x" }
                }
                """;
        XapiStatementValidator.ValidationResult result = validator.validate(json(bad));
        assertThat(result.isValid()).isFalse();
        assertThat(result.errors()).anySatisfy(e -> assertThat(e).contains("identifier"));
    }

    @Test
    void isStatelessAcrossInterleavedCalls() {
        // A previous invalid validation must not leak errors into a subsequent valid one.
        validator.validate(json("{}"));
        XapiStatementValidator.ValidationResult good = validator.validate(json(VALID_STATEMENT));
        assertThat(good.isValid()).isTrue();
        assertThat(good.errors()).isEmpty();
    }
}
