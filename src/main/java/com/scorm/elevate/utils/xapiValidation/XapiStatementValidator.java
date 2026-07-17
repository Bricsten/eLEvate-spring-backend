package com.scorm.elevate.utils.xapiValidation;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.stereotype.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
@Component
public class XapiStatementValidator {

    private static final Pattern IRI_PATTERN = Pattern.compile("^https?://[^\\s/$.?#].[^\\s]*$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    /**
     * Immutable result of validating a single xAPI statement. Keeping the outcome in a
     * returned value (rather than an instance field) makes this validator stateless and
     * safe to share as a singleton across concurrent ingest requests.
     */
    public record ValidationResult(boolean valid, List<String> errors) {
        public boolean isValid() {
            return valid;
        }
    }

    public ValidationResult validate(JsonNode statement) {
        List<String> errors = new ArrayList<>();
        if (statement == null) {
            errors.add("Statement cannot be null");
            return new ValidationResult(false, List.copyOf(errors));
        }
        validateRequiredFields(statement, errors);
        validateActor(statement.get("actor"), errors);
        validateVerb(statement.get("verb"), errors);
        validateObject(statement.get("object"), errors);
        if (statement.has("context")) validateContext(statement.get("context"), errors);
        if (statement.has("result")) validateResult(statement.get("result"), errors);
        if (statement.has("timestamp")) validateTimestamp(statement.get("timestamp"), errors);
        return new ValidationResult(errors.isEmpty(), List.copyOf(errors));
    }

    private void validateRequiredFields(JsonNode statement, List<String> errors) {
        if (!statement.has("actor")) errors.add("Missing required field: actor");
        if (!statement.has("verb")) errors.add("Missing required field: verb");
        if (!statement.has("object")) errors.add("Missing required field: object");
    }

    private void validateActor(JsonNode actor, List<String> errors) {
        if (actor == null) return;
        if (!actor.has("objectType") || !"Agent".equals(actor.get("objectType").asText())) {
            errors.add("actor.objectType must be 'Agent'");
        }
        if (!actor.has("name") && !actor.has("mbox") && !actor.has("account") && !actor.has("openid") && !actor.has("mbox_sha1sum")) {
            errors.add("actor must have at least one identifier: name, mbox, account, openid, or mbox_sha1sum");
        }
        if (actor.has("mbox")) {
            String mbox = actor.get("mbox").asText();
            if (!EMAIL_PATTERN.matcher(mbox).matches() && !mbox.startsWith("mailto:")) {
                errors.add("actor.mbox must be a valid mailto: URI");
            }
        }
        if (actor.has("account")) {
            JsonNode account = actor.get("account");
            if (!account.has("homePage") || !IRI_PATTERN.matcher(account.get("homePage").asText()).matches()) {
                errors.add("actor.account.homePage must be a valid IRI");
            }
            if (!account.has("name")) {
                errors.add("actor.account.name is required");
            }
        }
    }

    private void validateVerb(JsonNode verb, List<String> errors) {
        if (verb == null) return;
        if (!verb.has("id") || !IRI_PATTERN.matcher(verb.get("id").asText()).matches()) {
            errors.add("verb.id must be a valid IRI");
        }
        if (verb.has("display")) {
            JsonNode display = verb.get("display");
            if (!display.isObject()) {
                errors.add("verb.display must be an object with language maps");
            }
        }
    }

    private void validateObject(JsonNode object, List<String> errors) {
        if (object == null) return;
        if (!object.has("objectType")) {
            errors.add("object.objectType is required");
            return;
        }
        String objType = object.get("objectType").asText();
        if (!"Activity".equals(objType) && !"Agent".equals(objType) && !"StatementRef".equals(objType) && !"SubStatement".equals(objType)) {
            errors.add("object.objectType must be Activity, Agent, StatementRef, or SubStatement");
        }
        if ("Activity".equals(objType)) {
            if (!object.has("id") || !IRI_PATTERN.matcher(object.get("id").asText()).matches()) {
                errors.add("object.id must be a valid IRI for Activity type");
            }
        }
    }

    private void validateContext(JsonNode context, List<String> errors) {
        if (context.has("registration") && !context.get("registration").isTextual()) {
            errors.add("context.registration must be a UUID string");
        }
    }

    private void validateResult(JsonNode result, List<String> errors) {
        if (result.has("score")) {
            JsonNode score = result.get("score");
            if (score.has("scaled")) {
                double scaled = score.get("scaled").asDouble();
                if (scaled < -1.0 || scaled > 1.0) {
                    errors.add("result.score.scaled must be between -1.0 and 1.0");
                }
            }
        }
    }

    private void validateTimestamp(JsonNode timestamp, List<String> errors) {
        try {
            java.time.Instant.parse(timestamp.asText());
        } catch (Exception e) {
            errors.add("timestamp must be a valid ISO 8601 datetime");
        }
    }
}