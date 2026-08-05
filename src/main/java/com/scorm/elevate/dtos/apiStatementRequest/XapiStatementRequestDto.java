package com.scorm.elevate.dtos.apiStatementRequest;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

public record XapiStatementRequestDto(
        String statementId,
        String verb,
        UUID scormContentId,
        Integer versionNumber,
        UUID registrationId,
        String actorIdentifier,
        Boolean completion,
        Double scoreScaled,
        Boolean success,
        String objectId,
        String objectName,
        String timestamp
) {
    private static final String ACTIVITY_ID_EXT = "https://elevate.app/xapi/extensions/activity-id";
    private static final String ACTIVITY_NAME_EXT = "https://elevate.app/xapi/extensions/activity-name";

    public static XapiStatementRequestDto fromJson(JsonNode node) {
        String statementId = node.has("id") ? node.get("id").asText() : null;

        String verb = extractVerb(node);
        UUID scormContentId = extractScormContentId(node);
        Integer versionNumber = extractVersionNumber(node);
        UUID registrationId = extractRegistrationId(node);
        String actorIdentifier = extractActorIdentifier(node);
        Boolean completion = extractCompletion(node);
        Double scoreScaled = extractScoreScaled(node);
        Boolean success = extractSuccess(node);
        String objectId = extractResultExtension(node, ACTIVITY_ID_EXT);
        String objectName = extractResultExtension(node, ACTIVITY_NAME_EXT);
        String timestamp = node.has("timestamp") ? node.get("timestamp").asText() : null;

        return new XapiStatementRequestDto(
                statementId, verb, scormContentId, versionNumber, registrationId,
                actorIdentifier, completion, scoreScaled, success, objectId, objectName, timestamp
        );
    }

    /** Reads a string value from result.extensions[key] (where the SCO puts the lesson/question id + name). */
    private static String extractResultExtension(JsonNode node, String key) {
        if (node.has("result") && node.get("result").has("extensions")) {
            JsonNode extensions = node.get("result").get("extensions");
            if (extensions.has(key) && extensions.get(key).isTextual()) {
                return extensions.get(key).asText();
            }
        }
        return null;
    }

    private static String extractVerb(JsonNode node) {
        if (!node.has("verb")) {
            return null;
        }
        JsonNode verbNode = node.get("verb");
        if (verbNode.isTextual()) {
            return verbNode.asText();
        }
        if (verbNode.has("id")) {
            return verbNode.get("id").asText();
        }
        return null;
    }

    private static UUID extractScormContentId(JsonNode node) {
        if (node.has("scormContentId")) {
            return parseUuid(node.get("scormContentId").asText());
        }
        if (node.has("object") && node.get("object").has("id")) {
            return parseUuid(extractContentIdFromActivityIri(node.get("object").get("id").asText()));
        }
        return null;
    }

    private static Integer extractVersionNumber(JsonNode node) {
        if (node.has("versionNumber")) {
            return node.get("versionNumber").asInt();
        }
        if (node.has("context") && node.get("context").has("extensions")) {
            JsonNode extensions = node.get("context").get("extensions");
            if (extensions.has("https://elevate.app/xapi/extensions/version")) {
                return extensions.get("https://elevate.app/xapi/extensions/version").asInt();
            }
            if (extensions.has("http://elevate.com/version")) {
                return extensions.get("http://elevate.com/version").asInt();
            }
        }
        return null;
    }

    private static UUID extractRegistrationId(JsonNode node) {
        if (node.has("registrationId")) {
            return parseUuid(node.get("registrationId").asText());
        }
        if (node.has("context") && node.get("context").has("registration")) {
            return parseUuid(node.get("context").get("registration").asText());
        }
        return null;
    }

    private static String extractActorIdentifier(JsonNode node) {
        if (!node.has("actor")) {
            return null;
        }
        JsonNode actor = node.get("actor");
        if (actor.has("account") && actor.get("account").has("name")) {
            return actor.get("account").get("name").asText();
        }
        if (actor.has("mbox")) {
            return actor.get("mbox").asText();
        }
        if (actor.has("name")) {
            return actor.get("name").asText();
        }
        return null;
    }

    private static Boolean extractCompletion(JsonNode node) {
        if (node.has("completion")) {
            return node.get("completion").asBoolean();
        }
        if (node.has("result") && node.get("result").has("completion")) {
            return node.get("result").get("completion").asBoolean();
        }
        return null;
    }

    private static Double extractScoreScaled(JsonNode node) {
        if (node.has("scoreScaled")) {
            return node.get("scoreScaled").asDouble();
        }
        if (node.has("result") && node.get("result").has("score")
                && node.get("result").get("score").has("scaled")) {
            return node.get("result").get("score").get("scaled").asDouble();
        }
        return null;
    }

    private static Boolean extractSuccess(JsonNode node) {
        if (node.has("result") && node.get("result").has("success")) {
            return node.get("result").get("success").asBoolean();
        }
        return null;
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String extractContentIdFromActivityIri(String activityId) {
        if (activityId == null || activityId.isBlank()) {
            return null;
        }
        int lastSlash = activityId.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash < activityId.length() - 1) {
            return activityId.substring(lastSlash + 1);
        }
        return activityId;
    }
}
