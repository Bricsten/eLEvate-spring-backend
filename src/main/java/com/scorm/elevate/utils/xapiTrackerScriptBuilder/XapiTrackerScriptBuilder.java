package com.scorm.elevate.utils.xapiTrackerScriptBuilder;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class XapiTrackerScriptBuilder {

    private static final String VERSION_EXTENSION = "https://elevate.app/xapi/extensions/version";

    @Value("${app.public-base-url}")
    private String publicBaseUrl;

    @Value("${api.version:v1}")
    private String apiVersion;

    @Value("${app.frontend-base-url:http://localhost:3000}")
    private String frontendBaseUrl;

    /**
     * Builds an xAPI 1.0.3 tracker script for injection into exported SCORM packages.
     *
     * @param scormContentId  stable course identifier
     * @param versionNumber   package version
     * @param registrationId  per-download registration UUID (must exist in scorm_registration)
     * @param ingestToken     per-registration auth token (passed as URL query param for sendBeacon support)
     * @param courseTitle     human-readable course title for activity definition
     */
    public String build(
            UUID scormContentId,
            Integer versionNumber,
            UUID registrationId,
            String ingestToken,
            String courseTitle
    ) {
        if (ingestToken == null || ingestToken.isBlank()) {
            return """
                (function() {
                  window.__xapiTracker = { send: function() {} };
                })();
                """;
        }

        String regId = registrationId.toString();
        // Be forgiving of stray whitespace / trailing slashes in the configured base URL so a
        // sloppy PUBLIC_BASE_URL value (e.g. a pasted URL with a trailing space) cannot produce a
        // malformed endpoint that silently drops every statement.
        String base = publicBaseUrl != null ? publicBaseUrl.trim().replaceAll("/+$", "") : "";
        String safeApiVersion = apiVersion != null ? apiVersion.trim() : "v1";
        String activityId = base + "/activities/courses/" + scormContentId;
        String endpoint = base + "/api/" + safeApiVersion + "/xapi/statements?token=" + ingestToken;
        String stateEndpoint = base + "/api/" + safeApiVersion + "/xapi/activities/state";
        String certEndpoint = base + "/api/" + safeApiVersion + "/xapi/certificates/claim-link";
        String configEndpoint = base + "/api/" + safeApiVersion + "/xapi/packages/config";
        String frontendBase = frontendBaseUrl != null ? frontendBaseUrl.trim().replaceAll("/+$", "") : "";
        String safeTitle = escapeJs(courseTitle != null ? courseTitle : "Course");
        int version = versionNumber != null ? versionNumber : 1;

        return """
            (function() {
              var ENDPOINT = "%s";
              var ACTIVITY_ID = "%s";
              var CONTENT_ID = "%s";
              var VERSION = %d;
              var REGISTRATION = "%s";
              var COURSE_TITLE = "%s";
              var VERSION_EXT = "%s";
              var STATE_ENDPOINT = "%s";
              var STATE_TOKEN = "%s";
              var CERT_ENDPOINT = "%s";
              var CONFIG_ENDPOINT = "%s";
              var FRONTEND_BASE = "%s";
              var sentCompletion = false;

              var VERBS = {
                launched: "http://adlnet.gov/expapi/verbs/launched",
                initialized: "http://adlnet.gov/expapi/verbs/initialized",
                experienced: "http://adlnet.gov/expapi/verbs/experienced",
                progressed: "http://adlnet.gov/expapi/verbs/progressed",
                attempted: "http://adlnet.gov/expapi/verbs/attempted",
                answered: "http://adlnet.gov/expapi/verbs/answered",
                completed: "http://adlnet.gov/expapi/verbs/completed",
                passed: "http://adlnet.gov/expapi/verbs/passed",
                failed: "http://adlnet.gov/expapi/verbs/failed",
                resumed: "http://adlnet.gov/expapi/verbs/resumed",
                interacted: "http://adlnet.gov/expapi/verbs/interacted",
                submitted: "http://adlnet.gov/expapi/verbs/submitted",
                participated: "http://adlnet.gov/expapi/verbs/participated",
                terminated: "http://adlnet.gov/expapi/verbs/terminated",
                suspended: "http://adlnet.gov/expapi/verbs/suspended"
              };

              function findScormApi(win) {
                var maxDepth = 10;
                function scan(w, depth) {
                  if (!w || depth > maxDepth) return null;
                  if (w.API_1484_11) return w.API_1484_11;
                  if (w.API) return w.API;
                  try {
                    for (var i = 0; i < w.frames.length; i++) {
                      var found = scan(w.frames[i], depth + 1);
                      if (found) return found;
                    }
                  } catch (e) {}
                  return null;
                }
                return scan(win, 0);
              }

              function scormGet(api, element) {
                try {
                  if (api.GetValue) return api.GetValue(element) || "";
                  if (api.LMSGetValue) return api.LMSGetValue(element) || "";
                } catch (e) {}
                return "";
              }

              function buildActor() {
                var api = findScormApi(window);
                var learnerId = "";
                var learnerName = "";
                if (api) {
                  learnerId = scormGet(api, "cmi.learner_id") || scormGet(api, "cmi.core.student_id");
                  learnerName = scormGet(api, "cmi.learner_name") || scormGet(api, "cmi.core.student_name");
                }
                var homePage = window.location.origin || "http://unknown-lms";
                if (learnerId) {
                  return {
                    objectType: "Agent",
                    account: { homePage: homePage, name: learnerId },
                    name: learnerName || undefined
                  };
                }
                return {
                  objectType: "Agent",
                  account: { homePage: homePage, name: "anonymous-" + REGISTRATION.substring(0, 8) }
                };
              }

              function buildCourseObject() {
                return {
                  objectType: "Activity",
                  id: ACTIVITY_ID,
                  definition: {
                    name: { "en-US": COURSE_TITLE },
                    type: "http://adlnet.gov/expapi/activities/course"
                  }
                };
              }

              function buildStatement(verbKey, result) {
                var verbId = VERBS[verbKey] || verbKey;
                var stmt = {
                  id: crypto.randomUUID(),
                  actor: buildActor(),
                  verb: { id: verbId, display: { "en-US": verbKey } },
                  object: buildCourseObject(),
                  context: {
                    registration: REGISTRATION,
                    extensions: {}
                  },
                  timestamp: new Date().toISOString()
                };
                stmt.context.extensions[VERSION_EXT] = VERSION;
                if (result) stmt.result = result;
                return stmt;
              }

              function postStatement(body) {
                var json = JSON.stringify(body);
                try {
                  if (navigator.sendBeacon) {
                    navigator.sendBeacon(ENDPOINT, new Blob([json], { type: "application/json" }));
                    return;
                  }
                  fetch(ENDPOINT, {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: json,
                    keepalive: true
                  });
                } catch (e) { /* never break the course */ }
              }

              function send(verbKey, extra) {
                var result = null;
                if (extra) {
                  result = {};
                  if (extra.completion != null) result.completion = extra.completion;
                  if (extra.success != null) result.success = extra.success;
                  if (extra.scoreScaled != null) {
                    result.score = { scaled: extra.scoreScaled };
                  }
                  if (extra.score) result.score = extra.score;
                  if (extra.duration) result.duration = extra.duration;
                  if (extra.response) result.response = extra.response;
                  if (extra.progress != null || extra.activityId) {
                    result.extensions = result.extensions || {};
                    if (extra.progress != null) result.extensions["https://elevate.app/xapi/extensions/progress"] = extra.progress;
                    if (extra.activityId) result.extensions["https://elevate.app/xapi/extensions/activity-id"] = extra.activityId;
                    if (extra.activityName) result.extensions["https://elevate.app/xapi/extensions/activity-name"] = extra.activityName;
                  }
                }
                postStatement(buildStatement(verbKey, result));
              }

              function sendCompletion(extra) {
                if (sentCompletion) return;
                sentCompletion = true;
                send("completed", extra || { completion: true, success: true, score: { scaled: 1.0, raw: 100, min: 0, max: 100 } });
              }

              // xAPI State API bridge — lets the SCORM runtime persist/restore resume
              // data on the server (keyed by this registration) for cross-device continuation.
              function _stateUrl(stateId) {
                return STATE_ENDPOINT
                  + "?activityId=" + encodeURIComponent(ACTIVITY_ID)
                  + "&registration=" + encodeURIComponent(REGISTRATION)
                  + "&stateId=" + encodeURIComponent(stateId)
                  + "&token=" + encodeURIComponent(STATE_TOKEN);
              }
              function saveState(stateId, obj) {
                try {
                  fetch(_stateUrl(stateId), {
                    method: "PUT",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify(obj || {}),
                    keepalive: true
                  });
                } catch (e) { /* never break the course */ }
              }
              function loadState(stateId, cb) {
                try {
                  fetch(_stateUrl(stateId), { method: "GET" })
                    .then(function (r) { return r.ok ? r.json() : null; })
                    .then(function (data) { cb(data); })
                    .catch(function () { cb(null); });
                } catch (e) { cb(null); }
              }
              window.__elevateState = { save: saveState, load: loadState };

              // Live per-package config (certificate/participation/submission toggles + links),
              // so the package reflects admin changes without needing a re-download.
              function loadConfig(cb) {
                try {
                  fetch(CONFIG_ENDPOINT + "?registration=" + encodeURIComponent(REGISTRATION) + "&token=" + encodeURIComponent(STATE_TOKEN), { method: "GET" })
                    .then(function (r) { return r.ok ? r.json() : null; })
                    .then(function (data) { cb(data || {}); })
                    .catch(function () { cb({}); });
                } catch (e) { cb({}); }
              }
              // Ask eLEvate to mint a signed certificate-claim link for this completion.
              function mintCertificateClaim(cb) {
                try {
                  fetch(CERT_ENDPOINT + "?registration=" + encodeURIComponent(REGISTRATION) + "&token=" + encodeURIComponent(STATE_TOKEN), {
                    method: "POST",
                    headers: { "Content-Type": "application/json" }
                  })
                    .then(function (r) { return r.ok ? r.json() : null; })
                    .then(function (data) { cb(data && data.claimUrl ? data.claimUrl : null); })
                    .catch(function () { cb(null); });
                } catch (e) { cb(null); }
              }
              window.__elevateConfig = { load: loadConfig };
              window.__elevateCert = { mintClaim: mintCertificateClaim };
              // Builds the eLEvate participation page URL for this learner (carries reg + token).
              window.__elevateActivities = {
                participateUrl: function () {
                  return FRONTEND_BASE + "/participate?reg=" + encodeURIComponent(REGISTRATION) + "&token=" + encodeURIComponent(STATE_TOKEN);
                }
              };

              window.__xapiTracker = { send: send, sendCompletion: sendCompletion };
              // Only the course home page opens/closes the session. Lesson and quiz pages
              // just expose the tracker so they can emit progressed/answered statements,
              // otherwise every page load would inflate the launched/terminated counts.
              var isSubPage = /\\/(lessons|quizzes)\\//.test(window.location.pathname || "");
              if (!isSubPage) {
                send("launched");
                window.addEventListener("beforeunload", function() { send("terminated"); });
              }
            })();
            """.formatted(
                endpoint,
                activityId,
                scormContentId,
                version,
                regId,
                safeTitle,
                VERSION_EXTENSION,
                stateEndpoint,
                ingestToken,
                certEndpoint,
                configEndpoint,
                frontendBase
        );
    }

    private static String escapeJs(String value) {
        if (value == null) return "";
        return value
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }
}
