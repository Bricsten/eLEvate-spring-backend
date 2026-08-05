package com.scorm.elevate.utils.scormPortableRuntime;

import com.scorm.elevate.enums.ScormVersionType;
import org.springframework.stereotype.Component;

/**
 * Shared SCORM 1.2 / 2004 runtime assets for portable package export.
 * Packages use these files so other LMS players can locate the parent API and track CMI data.
 */
@Component
public class ScormPortableRuntime {

	public String buildApiJs(ScormVersionType scormVersion) {
		boolean isScorm2004 = scormVersion == ScormVersionType.SCORM_2004 || scormVersion == ScormVersionType.SCORM_13;
		String apiObjectName = isScorm2004 ? "API_1484_11" : "API";
		String initializeCall = isScorm2004 ? "Initialize(\"\")" : "LMSInitialize(\"\")";
		String getValueCall = isScorm2004 ? "GetValue(element)" : "LMSGetValue(element)";
		String setValueCall = isScorm2004 ? "SetValue(element, value)" : "LMSSetValue(element, value)";
		String commitCall = isScorm2004 ? "Commit(\"\")" : "LMSCommit(\"\")";
		String terminateCall = isScorm2004 ? "Terminate(\"\")" : "LMSFinish(\"\")";
		String getLastErrorCall = isScorm2004 ? "GetLastError()" : "LMSGetLastError()";
		String statusElement = isScorm2004 ? "cmi.completion_status" : "cmi.core.lesson_status";
		String successElement = "cmi.success_status";
		String scoreRawElement = isScorm2004 ? "cmi.score.raw" : "cmi.core.score.raw";
		String scoreMinElement = isScorm2004 ? "cmi.score.min" : "cmi.core.score.min";
		String scoreMaxElement = isScorm2004 ? "cmi.score.max" : "cmi.core.score.max";
		String scoreScaledElement = "cmi.score.scaled";
		String locationElement = isScorm2004 ? "cmi.location" : "cmi.core.lesson_location";
		String sessionTimeElement = isScorm2004 ? "cmi.session_time" : "cmi.core.session_time";
		String exitElement = isScorm2004 ? "cmi.exit" : "cmi.core.exit";
		String suspendDataElement = "cmi.suspend_data";
		String learnerNameElement = isScorm2004 ? "cmi.learner_name" : "cmi.core.student_name";
		String learnerIdElement = isScorm2004 ? "cmi.learner_id" : "cmi.core.student_id";

		return """
		        /**
		         * eLEvate portable SCORM API bridge.
		         * Finds the parent LMS runtime (%s) and maps common CMI fields.
		         */
		        var SCORM_API = (function () {
		            var _api = null;
		            var _initialized = false;
		            var _terminated = false;
		            var _standalone = false;
		            var _apiName = "%s";
		            var _scorm2004 = %s;
		            var _startMs = Date.now();
		            var _store = {};

		            function _findAPI(win) {
		                var attempts = 0;
		                var current = win;
		                while (attempts <= 10) {
		                    try {
		                        if (current[_apiName] != null) {
		                            return current[_apiName];
		                        }
		                        if (_scorm2004 && current.API_1484_11 != null) {
		                            return current.API_1484_11;
		                        }
		                        if (!_scorm2004 && current.API != null) {
		                            return current.API;
		                        }
		                    } catch (err) {
		                        break;
		                    }
		                    if (current.parent == null || current.parent === current) {
		                        break;
		                    }
		                    current = current.parent;
		                    attempts++;
		                }
		                return null;
		            }

		            function _getAPI() {
		                if (_api != null) {
		                    return _api;
		                }
		                _api = _findAPI(window);
		                if (_api == null && window.opener) {
		                    try { _api = _findAPI(window.opener); } catch (err) { /* ignore */ }
		                }
		                if (_api == null && window.top && window.top !== window) {
		                    try { _api = _findAPI(window.top); } catch (err) { /* ignore */ }
		                }
		                return _api;
		            }

		            function _asBool(result) {
		                return result === "true" || result === true || result === "True";
		            }

		            function _formatSessionTime(ms) {
		                var totalSeconds = Math.max(0, Math.floor(ms / 1000));
		                var hours = Math.floor(totalSeconds / 3600);
		                var minutes = Math.floor((totalSeconds %% 3600) / 60);
		                var seconds = totalSeconds %% 60;
		                if (_scorm2004) {
		                    return "PT" + hours + "H" + minutes + "M" + seconds + "S";
		                }
		                function pad(n) { return (n < 10 ? "0" : "") + n; }
		                return pad(hours) + ":" + pad(minutes) + ":" + pad(seconds) + ".00";
		            }

		            // Session time must accumulate across the package's pages (each page reload
		            // resets _startMs), so bank each page's elapsed time in localStorage and report
		            // the running total. The LMS rolls session_time into total_time at LMSFinish.
		            function _timeKey() {
		                try {
		                    var p = (window.location && window.location.pathname) || "";
		                    var marker = "/content/";
		                    var idx = p.lastIndexOf(marker); // last: the host LMS path may contain /content/ too
		                    var base = idx >= 0 ? p.substring(0, idx) : p.replace(/[^/]*$/, "");
		                    return "elevate_time:" + base;
		                } catch (err) {
		                    return "elevate_time:default";
		                }
		            }

		            function _getStoredMs() {
		                try {
		                    var raw = window.localStorage.getItem(_timeKey());
		                    var n = raw ? parseInt(raw, 10) : 0;
		                    return isNaN(n) ? 0 : n;
		                } catch (err) {
		                    return 0;
		                }
		            }

		            function _addStoredMs(ms) {
		                try {
		                    window.localStorage.setItem(_timeKey(), String(_getStoredMs() + Math.max(0, ms)));
		                } catch (err) {}
		            }

		            function bankTime() {
		                _addStoredMs(Date.now() - _startMs);
		                _startMs = Date.now();
		            }

		            function _writeSessionTime() {
		                var elapsed = _getStoredMs() + (Date.now() - _startMs);
		                return setValue("%s", _formatSessionTime(elapsed));
		            }

		            function initialize() {
		                if (_initialized) {
		                    return true;
		                }
		                var api = _getAPI();
		                if (!api) {
		                    _standalone = true;
		                    _initialized = true;
		                    console.warn("SCORM API not found. Running in standalone mode.");
		                    return true;
		                }
		                var result = api.%s;
		                _initialized = _asBool(result);
		                if (!_initialized) {
		                    // Multi-page packages re-run initialize() on every page (index, lessons, quizzes).
		                    // SCORM allows only one LMSInitialize per session, so pages after the first get
		                    // "false" (already initialized). The LMS session is still live and usable, so treat
		                    // it as initialized; otherwise every setValue on those pages (e.g. quiz score/status)
		                    // would silently no-op.
		                    _initialized = true;
		                }
		                if (_initialized) {
		                    _startMs = Date.now();
		                    if (!_scorm2004) {
		                        var existing = getValue("%s");
		                        if (!existing || existing === "not attempted" || existing === "unknown") {
		                            setValue("%s", "incomplete");
		                        }
		                    } else {
		                        var completion = getValue("%s");
		                        if (!completion || completion === "unknown" || completion === "not attempted") {
		                            setValue("%s", "incomplete");
		                        }
		                    }
		                    commit();
		                }
		                return _initialized;
		            }

		            function getValue(element) {
		                if (_standalone) {
		                    return _store[element] != null ? String(_store[element]) : "";
		                }
		                var api = _getAPI();
		                if (!api || !_initialized || _terminated) {
		                    return "";
		                }
		                try {
		                    return String(api.%s || "");
		                } catch (err) {
		                    return "";
		                }
		            }

		            function setValue(element, value) {
		                if (_standalone) {
		                    _store[element] = value;
		                    return true;
		                }
		                var api = _getAPI();
		                if (!api || !_initialized || _terminated) {
		                    return false;
		                }
		                try {
		                    var result = api.%s;
		                    return _asBool(result);
		                } catch (err) {
		                    return false;
		                }
		            }

		            function commit() {
		                _writeSessionTime();
		                if (_standalone) {
		                    return true;
		                }
		                var api = _getAPI();
		                if (!api || !_initialized || _terminated) {
		                    return false;
		                }
		                try {
		                    return _asBool(api.%s);
		                } catch (err) {
		                    return false;
		                }
		            }

		            function terminate(exitType) {
		                if (_terminated) {
		                    return true;
		                }
		                _writeSessionTime();
		                // Only default to "suspend" when no exit type is given. An explicit ""
		                // means a normal/complete exit (terminate("") on Mark Course Complete),
		                // so the LMS finalizes the attempt instead of keeping it resumable.
		                setValue("%s", exitType == null ? "suspend" : exitType);
		                commit();
		                if (_standalone) {
		                    _terminated = true;
		                    _initialized = false;
		                    return true;
		                }
		                var api = _getAPI();
		                if (!api || !_initialized) {
		                    return false;
		                }
		                try {
		                    var result = _asBool(api.%s);
		                    _terminated = true;
		                    _initialized = false;
		                    return result;
		                } catch (err) {
		                    return false;
		                }
		            }

		            function getLastError() {
		                if (_standalone) {
		                    return "0";
		                }
		                var api = _getAPI();
		                if (!api) {
		                    return "0";
		                }
		                try {
		                    return String(api.%s || "0");
		                } catch (err) {
		                    return "0";
		                }
		            }

		            // Cross-page progress store. SCORM suspend_data is unreliable when a
		            // package spans several separately-loaded pages (index, lessons, quizzes):
		            // commits race with navigation and reads come back empty. localStorage is
		            // shared across every page of the same package and survives navigation, so
		            // it is the source of truth for the completion gate.
		            function _progressKey() {
		                try {
		                    var p = (window.location && window.location.pathname) || "";
		                    var marker = "/content/";
		                    var idx = p.lastIndexOf(marker); // last: the host LMS path may contain /content/ too
		                    var base = idx >= 0 ? p.substring(0, idx) : p.replace(/[^/]*$/, "");
		                    return "elevate_progress:" + base;
		                } catch (err) {
		                    return "elevate_progress:default";
		                }
		            }
		
		            function readLocalProgress() {
		                try {
		                    var raw = window.localStorage.getItem(_progressKey());
		                    return raw ? JSON.parse(raw) : null;
		                } catch (err) {
		                    return null;
		                }
		            }
		
		            function writeLocalProgress(data) {
		                var ok = false;
		                try {
		                    window.localStorage.setItem(_progressKey(), JSON.stringify(data || {}));
		                    ok = true;
		                } catch (err) {}
		                try {
		                    // Mirror to the server State API for cross-device resume (best effort;
		                    // the tracker exposes __elevateState when the package reports xAPI).
		                    if (window.__elevateState) {
		                        window.__elevateState.save("elevate-resume", data || {});
		                    }
		                } catch (err) {}
		                return ok;
		            }

		            // Merge locally-stored progress with a server copy (from another device):
		            // completion markers are unioned, percent/score take the better value.
		            function _mergeProgress(local, remote) {
		                local = local || {};
		                remote = remote || {};
		                var merged = {};
		                merged.lessons = Object.assign({}, remote.lessons || {}, local.lessons || {});
		                merged.quizzes = Object.assign({}, remote.quizzes || {}, local.quizzes || {});
		                merged.total = local.total || remote.total || 0;
		                merged.percent = Math.max(local.percent || 0, remote.percent || 0);
		                var ls = local.score != null ? local.score : -1;
		                var rs = remote.score != null ? remote.score : -1;
		                var best = Math.max(ls, rs);
		                merged.score = best >= 0 ? best : null;
		                merged.lastLocation = local.lastLocation || remote.lastLocation || "index";
		                return merged;
		            }

		            // Pull the server's resume copy (if any) and merge it into localStorage, then
		            // invoke the callback so the page can re-render progress. This is what makes a
		            // fresh device continue where another one left off.
		            function syncFromServer(cb) {
		                try {
		                    if (!window.__elevateState) { if (cb) cb(false); return; }
		                    window.__elevateState.load("elevate-resume", function (remote) {
		                        if (remote && typeof remote === "object") {
		                            try {
		                                var raw = window.localStorage.getItem(_progressKey());
		                                var local = raw ? JSON.parse(raw) : null;
		                                window.localStorage.setItem(_progressKey(), JSON.stringify(_mergeProgress(local, remote)));
		                            } catch (err) {}
		                        }
		                        if (cb) cb(true);
		                    });
		                } catch (err) {
		                    if (cb) cb(false);
		                }
		            }
		
		            return {
		                initialize: initialize,
		                getValue: getValue,
		                setValue: setValue,
		                commit: commit,
		                bankTime: bankTime,
		                readLocalProgress: readLocalProgress,
		                writeLocalProgress: writeLocalProgress,
		                syncFromServer: syncFromServer,
		                terminate: terminate,
		                finish: terminate,
		                getLastError: getLastError,
		                setStatus: function (status) {
		                    if (_scorm2004) {
		                        if (status === "passed" || status === "failed") {
		                            setValue("%s", status);
		                            setValue("%s", status === "passed" ? "completed" : "incomplete");
		                            return true;
		                        }
		                        if (status === "completed" || status === "incomplete" || status === "not attempted" || status === "unknown") {
		                            return setValue("%s", status);
		                        }
		                        return setValue("%s", "incomplete");
		                    }
		                    return setValue("%s", status);
		                },
		                setScore: function (raw, min, max) {
		                    var safeRaw = Number(raw);
		                    var safeMin = min == null ? 0 : Number(min);
		                    var safeMax = max == null ? 100 : Number(max);
		                    setValue("%s", String(safeRaw));
		                    setValue("%s", String(safeMin));
		                    setValue("%s", String(safeMax));
		                    if (_scorm2004 && safeMax > safeMin) {
		                        var scaled = ((safeRaw - safeMin) / (safeMax - safeMin));
		                        setValue("%s", String(Math.max(0, Math.min(1, scaled)).toFixed(4)));
		                    }
		                    return commit();
		                },
		                setLocation: function (location) {
		                    return setValue("%s", location);
		                },
		                getLocation: function () {
		                    return getValue("%s");
		                },
		                setSuspendData: function (data) {
		                    var payload = typeof data === "string" ? data : JSON.stringify(data || {});
		                    if (payload.length > 4096) {
		                        payload = payload.substring(0, 4096);
		                    }
		                    return setValue("%s", payload);
		                },
		                getSuspendData: function () {
		                    return getValue("%s");
		                },
		                getStudentName: function () {
		                    return getValue("%s");
		                },
		                getStudentId: function () {
		                    return getValue("%s");
		                },
		                isInitialized: function () {
		                    return _initialized && !_terminated;
		                },
		                isStandalone: function () {
		                    return _standalone;
		                }
		            };
		        })();

		        if (typeof window !== "undefined") {
		            window.SCORM_API = SCORM_API;
	            window.addEventListener("load", function () {
	                SCORM_API.initialize();
	            });
	            window.addEventListener("beforeunload", function () {
	                if (SCORM_API.isInitialized()) {
	                    // Preserve the session during ordinary in-package navigation.
	                    // Explicit exit actions still call terminate() so the LMS gets a clean finish.
	                    SCORM_API.commit();
	                    SCORM_API.bankTime();
	                }
	            });
	        }
	        """.formatted(
				apiObjectName,
				apiObjectName,
				isScorm2004,
				sessionTimeElement,
				initializeCall,
				statusElement,
				statusElement,
				statusElement,
				statusElement,
				getValueCall,
				setValueCall,
				commitCall,
				exitElement,
				terminateCall,
				getLastErrorCall,
				successElement,
				statusElement,
				statusElement,
				statusElement,
				statusElement,
				scoreRawElement,
				scoreMinElement,
				scoreMaxElement,
				scoreScaledElement,
				locationElement,
				locationElement,
				suspendDataElement,
				suspendDataElement,
				learnerNameElement,
				learnerIdElement
		);
	}

	public String buildStyles() {
		return """
		        * { box-sizing: border-box; }
		        body {
		          margin: 0;
		          font-family: "Segoe UI", Tahoma, Geneva, Verdana, sans-serif;
		          background: #f8fafc;
		          color: #0f172a;
		          line-height: 1.55;
		        }
		        .shell {
		          max-width: 960px;
		          margin: 0 auto;
		          padding: 28px 20px 48px;
		        }
		        .hero {
		          background: #0f172a;
		          color: #fff;
		          border-radius: 18px;
		          padding: 24px;
		          margin-bottom: 20px;
		        }
		        .hero h1 { margin: 0 0 8px; font-size: 28px; }
		        .hero p { margin: 0; color: rgba(255,255,255,0.85); }
		        .hero-copy { margin: 0; color: rgba(255,255,255,0.85); }
		        .hero-copy p { margin: 0 0 8px; }
		        .hero-copy p:last-child { margin-bottom: 0; }
		        .panel {
		          background: #fff;
		          border: 1px solid #e2e8f0;
		          border-radius: 14px;
		          padding: 18px;
		          margin-bottom: 16px;
		        }
		        .panel h2 { margin: 0 0 12px; font-size: 18px; }
		        .list { list-style: none; padding: 0; margin: 0; }
		        .list li { margin: 0 0 8px; }
		        .list a {
		          display: block;
		          text-decoration: none;
		          color: #0f172a;
		          border: 1px solid #e2e8f0;
		          border-radius: 10px;
		          padding: 12px 14px;
		          background: #f8fafc;
		        }
		        .list a:hover { border-color: #94a3b8; background: #fff; }
		        .actions { display: flex; gap: 10px; flex-wrap: wrap; margin-top: 16px; }
		        button, .btn {
		          appearance: none;
		          border: none;
		          border-radius: 999px;
		          padding: 11px 18px;
		          background: #0f172a;
		          color: #fff;
		          font-weight: 600;
		          cursor: pointer;
		          text-decoration: none;
		          display: inline-block;
		        }
		        button.secondary, .btn.secondary {
		          background: #fff;
		          color: #0f172a;
		          border: 1px solid #cbd5e1;
		        }
		        .status {
		          margin-top: 12px;
		          font-size: 14px;
		          color: #475569;
		        }
		        .question {
		          border: 1px solid #e2e8f0;
		          border-radius: 12px;
		          padding: 14px;
		          margin-bottom: 12px;
		          background: #fff;
		        }
		        .question h3 { margin: 0 0 10px; font-size: 16px; }
		        .option { display: block; margin: 6px 0; }
		        .result {
		          margin-top: 14px;
		          padding: 12px 14px;
		          border-radius: 10px;
		          background: #ecfdf5;
		          color: #065f46;
		          border: 1px solid #a7f3d0;
		        }
		        """;
	}
}
