package com.scorm.elevate.service.lrsConfigurationService;

import com.scorm.elevate.dtos.lrsConfiguration.LrsTestConnectionResponseDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

@Component
@Slf4j
public class XapiLrsClient {

    private static final String XAPI_VERSION = "1.0.3";

    public LrsTestConnectionResponseDto testConnection(
            String endpointUrl,
            String authType,
            String username,
            String password,
            String bearerToken
    ) {
        String testStatement = buildTestStatementJson();
        return postStatement(endpointUrl, authType, username, password, bearerToken, testStatement, true);
    }

    public LrsDeliveryResult deliverStatement(
            String endpointUrl,
            String authType,
            String username,
            String password,
            String bearerToken,
            String rawStatementJson
    ) {
        LrsTestConnectionResponseDto response = postStatement(
                endpointUrl, authType, username, password, bearerToken, rawStatementJson, false
        );

        return new LrsDeliveryResult(
                response.success(),
                response.statusCode(),
                response.message()
        );
    }

    private LrsTestConnectionResponseDto postStatement(
            String endpointUrl,
            String authType,
            String username,
            String password,
            String bearerToken,
            String statementJson,
            boolean isTest
    ) {
        String statementsUrl = buildStatementsUrl(endpointUrl);
        Instant testedAt = Instant.now();

        try {
            WebClient client = WebClient.builder()
                    .baseUrl(statementsUrl)
                    .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .defaultHeader("X-Experience-API-Version", XAPI_VERSION)
                    .defaultHeaders(headers -> applyAuth(headers, authType, username, password, bearerToken))
                    .build();

            client.post()
                    .bodyValue(statementJson)
                    .retrieve()
                    .toBodilessEntity()
                    .block();

            return new LrsTestConnectionResponseDto(
                    true,
                    204,
                    isTest ? "LRS connection successful" : "Statement delivered",
                    testedAt
            );
        } catch (WebClientResponseException ex) {
            log.warn("LRS request failed with status {}: {}", ex.getStatusCode().value(), ex.getResponseBodyAsString());
            return new LrsTestConnectionResponseDto(
                    false,
                    ex.getStatusCode().value(),
                    truncate(ex.getResponseBodyAsString(), 500),
                    testedAt
            );
        } catch (Exception ex) {
            log.warn("LRS request failed: {}", ex.getMessage());
            return new LrsTestConnectionResponseDto(
                    false,
                    0,
                    truncate(ex.getMessage(), 500),
                    testedAt
            );
        }
    }

    /**
     * Normalises the configured endpoint into the xAPI statements URL.
     * Tolerates a trailing slash (e.g. Veracity's "https://.../xapi/") and a
     * pasted full ".../statements" URL, so both resolve to a single valid path.
     */
    private static String buildStatementsUrl(String endpointUrl) {
        String base = endpointUrl == null ? "" : endpointUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base.endsWith("/statements") ? base : base + "/statements";
    }

    private static void applyAuth(
            HttpHeaders headers,
            String authType,
            String username,
            String password,
            String bearerToken
    ) {
        if ("bearer".equalsIgnoreCase(authType) && bearerToken != null && !bearerToken.isBlank()) {
            headers.setBearerAuth(bearerToken);
            return;
        }
        if (username != null && password != null) {
            String token = Base64.getEncoder().encodeToString(
                    (username + ":" + password).getBytes(StandardCharsets.UTF_8)
            );
            headers.set(HttpHeaders.AUTHORIZATION, "Basic " + token);
        }
    }

    private static String buildTestStatementJson() {
        String id = UUID.randomUUID().toString();
        return """
                {
                  "id": "%s",
                  "actor": {
                    "objectType": "Agent",
                    "account": {
                      "homePage": "https://elevate.app",
                      "name": "lrs-connection-test"
                    }
                  },
                  "verb": {
                    "id": "http://adlnet.gov/expapi/verbs/experienced",
                    "display": { "en-US": "experienced" }
                  },
                  "object": {
                    "objectType": "Activity",
                    "id": "https://elevate.app/activities/lrs-connection-test"
                  },
                  "timestamp": "%s"
                }
                """.formatted(id, Instant.now());
    }

    private static String truncate(String value, int maxLength) {
        if (value == null) {
            return "Unknown LRS error";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    public record LrsDeliveryResult(boolean success, int statusCode, String message) {}
}
