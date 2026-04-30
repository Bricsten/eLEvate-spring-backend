package com.scorm.elevate.utils.scormPackageBuilder;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Component
public class ScormPackageBuilder {

		// ─── Build the full SCORM ZIP ──────────────────────────────────────────────
		public byte[] buildScormZip(ScormContent content) {
			try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
			     ZipOutputStream zos = new ZipOutputStream(baos)) {
				
				// 1. Add imsmanifest.xml
				String manifest = buildManifest(content);
				addZipEntry(zos, "imsmanifest.xml", manifest.getBytes());
				
				// 2. Add the SCORM schema files (required by SCORM 1.2 spec)
				addZipEntry(zos, "adlcp_rootv1p2.xsd",    scorm12Schema());
				addZipEntry(zos, "imscp_rootv1p1p2.xsd",  imsCpSchema());
				addZipEntry(zos, "ims_xml.xsd",            imsXmlSchema());
				
				// 3. Add launcher index.html that embeds the content
				String launcherHtml = buildLauncherHtml(content);
				addZipEntry(zos, "content/index.html", launcherHtml.getBytes());
				
				// 4. Add the actual content file downloaded from Cloudinary
				byte[] contentBytes = downloadFromUrl(content.getUploadPackages());
				String contentFileName = resolveContentFileName(content);
				addZipEntry(zos, "content/" + contentFileName, contentBytes);
				
				// 5. Add a basic styles.css
				addZipEntry(zos, "content/styles.css", buildStyles().getBytes());
				
				// 6. Add the SCORM API JavaScript bridge
				addZipEntry(zos, "content/scorm_api.js", buildScormApiJs().getBytes());
				
				zos.finish();
				log.info("SCORM ZIP built successfully for: {}", content.getTitle());
				return baos.toByteArray();
				
			} catch (Exception e) {
				log.error("Failed to build SCORM ZIP for id: {}", content.getId(), e);
				throw new BadRequestException("Failed to build SCORM package: " + e.getMessage());
			}
		}
		
		// ─── imsmanifest.xml ──────────────────────────────────────────────────────
		private String buildManifest(ScormContent content) {
			String identifier  = "ELEVATE_" + content.getId().toString().replace("-", "").toUpperCase();
			String contentFile = resolveContentFileName(content);
			
			return """
		                <?xml version="1.0" encoding="UTF-8"?>
		                <manifest identifier="%s"
		                          version="1.0"
		                          xmlns="http://www.imsproject.org/xsd/imscp_rootv1p1p2"
		                          xmlns:adlcp="http://www.adlnet.org/xsd/adlcp_rootv1p2"
		                          xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
		                          xsi:schemaLocation="http://www.imsproject.org/xsd/imscp_rootv1p1p2
		                                              imscp_rootv1p1p2.xsd
		                                              http://www.adlnet.org/xsd/adlcp_rootv1p2
		                                              adlcp_rootv1p2.xsd">
		
		                    <metadata>
		                        <schema>ADL SCORM</schema>
		                        <schemaversion>1.2</schemaversion>
		                        <lom xmlns="http://ltsc.ieee.org/xsd/LOM">
		                            <general>
		                                <title><string language="%s">%s</string></title>
		                                <description><string language="%s">%s</string></description>
		                                <keyword><string language="%s">%s</string></keyword>
		                            </general>
		                            <lifecycle>
		                                <version><string>%s</string></version>
		                                <contribute>
		                                    <role><source>LOMv1.0</source><value>Author</value></role>
		                                    <entity>%s</entity>
		                                </contribute>
		                            </lifecycle>
		                            <technical>
		                                <format>application/zip</format>
		                            </technical>
		                            <educational>
		                                <difficulty>%s</difficulty>
		                                <typicalLearningTime>
		                                    <duration>PT%dM</duration>
		                                </typicalLearningTime>
		                                <language>%s</language>
		                            </educational>
		                        </lom>
		                    </metadata>
		
		                    <organizations default="ORG_%s">
		                        <organization identifier="ORG_%s">
		                            <title>%s</title>
		                            <item identifier="ITEM_001" identifierref="RES_001">
		                                <title>%s</title>
		                                <adlcp:prerequisites type="aicc_script"/>
		                                <adlcp:maxtimeallowed/>
		                                <adlcp:timelimitaction>exit,no message</adlcp:timelimitaction>
		                                <adlcp:datafromlms/>
		                                <adlcp:masteryscore>%d</adlcp:masteryscore>
		                            </item>
		                        </organization>
		                    </organizations>
		
		                    <resources>
		                        <resource identifier="RES_001"
		                                  type="webcontent"
		                                  adlcp:scormtype="sco"
		                                  href="content/index.html">
		                            <file href="content/index.html"/>
		                            <file href="content/styles.css"/>
		                            <file href="content/scorm_api.js"/>
		                            <file href="content/%s"/>
		                        </resource>
		                    </resources>
		
		                </manifest>
		                """.formatted(
					identifier,
					content.getLanguage().name().toLowerCase(),
					escapeXml(content.getTitle()),
					content.getLanguage().name().toLowerCase(),
					escapeXml(content.getDescription()),
					content.getLanguage().name().toLowerCase(),
					content.getKeywords() != null ? escapeXml(content.getKeywords()) : "",
					content.getPackageVersion() != null ? content.getPackageVersion() : "1.0",
					escapeXml(content.getAuthorName()),
					content.getDifficulty().name().toLowerCase(),
					content.getEstimatedDuration(),
					content.getLanguage().name().toLowerCase(),
					identifier,
					identifier,
					escapeXml(content.getTitle()),
					escapeXml(content.getTitle()),
					80,
					contentFile
			);
		}
		
		// ─── Launcher index.html ───────────────────────────────────────────────────
		private String buildLauncherHtml(ScormContent content) {
			String contentFile   = resolveContentFileName(content);
			boolean isVideo      = isVideoFile(content.getUploadPackages());
			boolean isPdf        = isPdfFile(content.getUploadPackages());
			
			String contentEmbed;
			if (isVideo) {
				contentEmbed = """
		                    <video id="courseVideo" controls onended="onContentComplete()">
		                        <source src="%s" type="video/mp4">
		                        Your browser does not support the video tag.
		                    </video>
		                    """.formatted(contentFile);
			} else if (isPdf) {
				contentEmbed = """
		                    <iframe id="courseFrame"
		                            src="%s"
		                            onload="onContentComplete()">
		                    </iframe>
		                    """.formatted(contentFile);
			} else {
				contentEmbed = """
		                    <iframe id="courseFrame"
		                            src="%s"
		                            onload="onContentComplete()">
		                    </iframe>
		                    """.formatted(contentFile);
			}
			
			return """
		                <!DOCTYPE html>
		                <html lang="en">
		                <head>
		                    <meta charset="UTF-8"/>
		                    <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
		                    <title>%s</title>
		                    <link rel="stylesheet" href="styles.css"/>
		                    <script src="scorm_api.js"></script>
		                </head>
		                <body>
		                    <div class="scorm-wrapper">
		                        <div class="scorm-header">
		                            <h1>%s</h1>
		                            <p class="author">By %s</p>
		                        </div>
		
		                        <div class="content-area">
		                            %s
		                        </div>
		
		                        <div class="scorm-footer">
		                            <button onclick="markComplete()" class="complete-btn">
		                                Mark as Complete
		                            </button>
		                            <span id="status-text" class="status">Not Started</span>
		                        </div>
		                    </div>
		
		                    <script>
		                        // Initialize SCORM on page load
		                        window.onload = function() {
		                            SCORM_API.initialize();
		                            SCORM_API.setStatus("incomplete");
		                            document.getElementById("status-text").innerText = "In Progress";
		                        };
		
		                        // Called when video ends or iframe loads
		                        function onContentComplete() {
		                            document.getElementById("status-text").innerText = "Content Loaded";
		                        }
		
		                        // Called when user clicks Mark as Complete
		                        function markComplete() {
		                            SCORM_API.setScore(100, 0, 100);
		                            SCORM_API.setStatus("passed");
		                            SCORM_API.commit();
		                            SCORM_API.terminate();
		                            document.getElementById("status-text").innerText = "Completed ✓";
		                            document.querySelector(".complete-btn").disabled = true;
		                        }
		
		                        // Save progress and exit
		                        window.onbeforeunload = function() {
		                            SCORM_API.commit();
		                            SCORM_API.terminate();
		                        };
		                    </script>
		                </body>
		                </html>
		                """.formatted(
					escapeXml(content.getTitle()),
					escapeXml(content.getTitle()),
					escapeXml(content.getAuthorName()),
					contentEmbed
			);
		}
		
		// ─── SCORM API JavaScript Bridge ──────────────────────────────────────────
		private String buildScormApiJs() {
			return """
		                /**
		                 * SCORM 1.2 API Bridge
		                 * Communicates with the LMS via window.API (SCORM 1.2)
		                 * Generated by Elevate LMS
		                 */
		                var SCORM_API = (function () {
		
		                    var _api = null;
		                    var _initialized = false;
		
		                    // Find the SCORM API in parent windows
		                    function _findAPI(win) {
		                        var attempts = 0;
		                        while (win.API == null && attempts <= 7) {
		                            if (win.parent == null || win.parent == win) break;
		                            win = win.parent;
		                            attempts++;
		                        }
		                        return win.API || null;
		                    }
		
		                    function _getAPI() {
		                        if (_api == null) {
		                            _api = _findAPI(window);
		                        }
		                        if (_api == null && window.opener) {
		                            _api = _findAPI(window.opener);
		                        }
		                        return _api;
		                    }
		
		                    return {
		
		                        initialize: function () {
		                            var api = _getAPI();
		                            if (!api) {
		                                console.warn("SCORM API not found. Running in standalone mode.");
		                                return false;
		                            }
		                            var result = api.LMSInitialize("");
		                            _initialized = (result === "true" || result === true);
		                            console.log("SCORM LMSInitialize:", _initialized);
		                            return _initialized;
		                        },
		
		                        getValue: function (element) {
		                            var api = _getAPI();
		                            if (!api || !_initialized) return "";
		                            return api.LMSGetValue(element);
		                        },
		
		                        setValue: function (element, value) {
		                            var api = _getAPI();
		                            if (!api || !_initialized) return false;
		                            var result = api.LMSSetValue(element, value);
		                            return result === "true" || result === true;
		                        },
		
		                        commit: function () {
		                            var api = _getAPI();
		                            if (!api || !_initialized) return false;
		                            return api.LMSCommit("");
		                        },
		
		                        terminate: function () {
		                            var api = _getAPI();
		                            if (!api || !_initialized) return false;
		                            var result = api.LMSFinish("");
		                            _initialized = false;
		                            return result === "true" || result === true;
		                        },
		
		                        setStatus: function (status) {
		                            // SCORM 1.2 valid values:
		                            // passed, failed, completed, incomplete, browsed, not attempted
		                            return this.setValue("cmi.core.lesson_status", status);
		                        },
		
		                        setScore: function (raw, min, max) {
		                            this.setValue("cmi.core.score.raw",  raw);
		                            this.setValue("cmi.core.score.min",  min);
		                            this.setValue("cmi.core.score.max",  max);
		                        },
		
		                        setLocation: function (location) {
		                            return this.setValue("cmi.core.lesson_location", location);
		                        },
		
		                        getLocation: function () {
		                            return this.getValue("cmi.core.lesson_location");
		                        },
		
		                        setSuspendData: function (data) {
		                            return this.setValue("cmi.suspend_data", data);
		                        },
		
		                        getSuspendData: function () {
		                            return this.getValue("cmi.suspend_data");
		                        },
		
		                        getStudentName: function () {
		                            return this.getValue("cmi.core.student_name");
		                        }
		                    };
		                })();
		                """;
		}
		
		// ─── Basic CSS ─────────────────────────────────────────────────────────────
		private String buildStyles() {
			return """
		                * { margin: 0; padding: 0; box-sizing: border-box; }
		
		                body {
		                    font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
		                    background: #f0f4f8;
		                    color: #333;
		                }
		
		                .scorm-wrapper {
		                    display: flex;
		                    flex-direction: column;
		                    height: 100vh;
		                    max-width: 1200px;
		                    margin: 0 auto;
		                    background: #fff;
		                    box-shadow: 0 0 20px rgba(0,0,0,0.1);
		                }
		
		                .scorm-header {
		                    background: linear-gradient(135deg, #0d6e4f, #065f46);
		                    color: white;
		                    padding: 20px 32px;
		                }
		
		                .scorm-header h1 { font-size: 22px; font-weight: 700; }
		                .scorm-header .author { font-size: 13px; color: #a7f3d0; margin-top: 4px; }
		
		                .content-area {
		                    flex: 1;
		                    overflow: hidden;
		                    background: #000;
		                    display: flex;
		                    align-items: center;
		                    justify-content: center;
		                }
		
		                .content-area iframe,
		                .content-area video {
		                    width: 100%;
		                    height: 100%;
		                    border: none;
		                }
		
		                .scorm-footer {
		                    background: #f8f9fa;
		                    padding: 16px 32px;
		                    display: flex;
		                    align-items: center;
		                    justify-content: space-between;
		                    border-top: 1px solid #e5e7eb;
		                }
		
		                .complete-btn {
		                    background: linear-gradient(135deg, #0d6e4f, #065f46);
		                    color: white;
		                    border: none;
		                    padding: 12px 28px;
		                    border-radius: 50px;
		                    font-size: 15px;
		                    font-weight: 600;
		                    cursor: pointer;
		                    transition: opacity 0.2s;
		                }
		
		                .complete-btn:hover   { opacity: 0.9; }
		                .complete-btn:disabled { opacity: 0.5; cursor: not-allowed; }
		
		                .status {
		                    font-size: 14px;
		                    color: #6b7280;
		                    font-weight: 500;
		                }
		                """;
		}
		
		// ─── SCORM Schema stubs ────────────────────────────────────────────────────
		private byte[] scorm12Schema() {
			return "<!-- ADL SCORM 1.2 Schema -->".getBytes();
		}
		
		private byte[] imsCpSchema() {
			return "<!-- IMS Content Packaging Schema -->".getBytes();
		}
		
		private byte[] imsXmlSchema() {
			return "<!-- IMS XML Schema -->".getBytes();
		}
		
		// ─── Helpers ──────────────────────────────────────────────────────────────
		private void addZipEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
			ZipEntry entry = new ZipEntry(name);
			zos.putNextEntry(entry);
			zos.write(data);
			zos.closeEntry();
		}
		
		private byte[] downloadFromUrl(String url) {
			try {
				HttpClient client = HttpClient.newHttpClient();
				HttpRequest request = HttpRequest.newBuilder()
						                      .uri(URI.create(url))
						                      .GET()
						                      .build();
				HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
				return response.body();
			} catch (Exception e) {
				throw new BadRequestException("Failed to download content from Cloudinary: " + e.getMessage());
			}
		}
		
		private String resolveContentFileName(ScormContent content) {
			String url = content.getUploadPackages();
			if (url == null) return "content.bin";
			String[] parts = url.split("/");
			String last = parts[parts.length - 1].split("\\?")[0];
			return last.isBlank() ? "content.bin" : last;
		}
		
		private boolean isVideoFile(String url) {
			if (url == null) return false;
			String lower = url.toLowerCase();
			return lower.contains(".mp4") || lower.contains(".webm")
					       || lower.contains(".mov") || lower.contains(".mpeg")
					       || lower.contains("/video/");
		}
		
		private boolean isPdfFile(String url) {
			if (url == null) return false;
			return url.toLowerCase().contains(".pdf");
		}
		
		private String escapeXml(String input) {
			if (input == null) return "";
			return input.replace("&", "&amp;")
					       .replace("<", "&lt;")
					       .replace(">", "&gt;")
					       .replace("\"", "&quot;")
					       .replace("'", "&apos;");
		}
}