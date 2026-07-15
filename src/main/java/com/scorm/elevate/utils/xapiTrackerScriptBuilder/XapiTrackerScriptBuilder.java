package com.scorm.elevate.utils.xapiTrackerScriptBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.UUID;
@Component
public class XapiTrackerScriptBuilder {

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @Value("${app.xapi.ingest-key}")
    private String ingestKey;

    public String build(UUID scormContentId, Integer versionNumber, UUID registrationId) {
        return """
            (function() {
              var ENDPOINT = "%s/api/v1/xapi/statements";
              var CONTENT_ID = "%s";
              var VERSION = %d;
              var REGISTRATION = "%s";
              var INGEST_KEY = "%s";

              function send(verb, extra) {
                var body = Object.assign({
                  verb: verb,
                  scormContentId: CONTENT_ID,
                  versionNumber: VERSION,
                  registrationId: REGISTRATION,
                  timestamp: new Date().toISOString()
                }, extra || {});
                try {
                  navigator.sendBeacon
                    ? navigator.sendBeacon(ENDPOINT, new Blob([JSON.stringify(body)], {type: "application/json"}))
                    : fetch(ENDPOINT, {
                        method: "POST",
                        headers: { "Content-Type": "application/json", "X-Ingest-Key": INGEST_KEY },
                        body: JSON.stringify(body),
                        keepalive: true
                      });
                } catch (e) { /* fail silently, never break the course */ }
              }

              window.__xapiTracker = { send: send };
              send("launched");
              window.addEventListener("beforeunload", function() { send("terminated"); });
            })();
            """.formatted(publicBaseUrl, scormContentId, versionNumber, registrationId, ingestKey);
    }
}