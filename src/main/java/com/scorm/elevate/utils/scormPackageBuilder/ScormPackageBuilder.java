package com.scorm.elevate.utils.scormPackageBuilder;

import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.dtos.scormContent.ScormManifestResponseDto;
import com.scorm.elevate.dtos.scormContent.ScormManifestResourceResponseDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftAssetRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftLessonRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftQuizRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftResponseDto;
import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.enums.ScormVersionType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.utils.scormPortableRuntime.ScormPortableRuntime;
import com.scorm.elevate.utils.xapiTrackerScriptBuilder.XapiTrackerScriptBuilder;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScormPackageBuilder {

	private final MinioConfig minioConfig;
	private final ScormPortableRuntime scormPortableRuntime;
	private final XapiTrackerScriptBuilder xapiTrackerScriptBuilder;

	public String buildLaunchPageHtml(ScormContent content) {
		if (isZipFile(content.getUploadPackages())) {
			return buildZipLaunchHtml(content, null);
		}
		return buildLegacyLaunchHtml(content);
	}

	public String buildLaunchPageHtml(ScormContent content, ScormManifestResponseDto manifest) {
		if (isZipFile(content.getUploadPackages())) {
			return buildZipLaunchHtml(content, manifest);
		}
		return buildLegacyLaunchHtml(content);
	}

	public String buildAuthoredLaunchPageHtml(
			ScormContent content,
			ScormManifestResponseDto manifest,
			ScormDraftResponseDto draft
	) {
		if (draft == null) {
			return buildLaunchPageHtml(content, manifest);
		}

		String manifestTitle = manifest != null && manifest.title() != null
				? escapeXml(manifest.title())
				: escapeXml(content.getTitle());
		String manifestDescription = manifest != null && manifest.description() != null
				? escapeXml(manifest.description())
				: escapeXml(content.getDescription());
		String lessonsHtml = renderDraftLessonCards(draft);
		String quizzesHtml = renderDraftQuizCards(draft);
		String assetsHtml = renderDraftAssetCards(draft);
		String lessonCount = String.valueOf(draft.lessonCount());
		String quizCount = String.valueOf(draft.quizCount());
		String assetCount = String.valueOf(draft.assetCount());
		String scormVersion = content.getScormVersion() != null ? escapeXml(content.getScormVersion().name()) : "SCORM_12";

		return """
		        <!DOCTYPE html>
		        <html lang="en">
		        <head>
		            <meta charset="UTF-8"/>
		            <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
		            <title>%s</title>
		            <style>
		                body {
		                    margin: 0;
		                    font-family: Inter, Arial, sans-serif;
		                    background: linear-gradient(180deg, #eef2ff 0%%, #ffffff 30%%, #ffffff 100%%);
		                    color: #0f172a;
		                }
		                .author-shell {
		                    max-width: 1120px;
		                    margin: 0 auto;
		                    padding: 32px 24px 48px;
		                }
		                .hero {
		                    background: linear-gradient(135deg, #0f172a, #1d4ed8);
		                    color: #fff;
		                    border-radius: 28px;
		                    padding: 28px;
		                    box-shadow: 0 24px 60px rgba(15, 23, 42, 0.18);
		                }
		                .hero h1 {
		                    margin: 0;
		                    font-size: 34px;
		                    line-height: 1.1;
		                }
		                .hero p {
		                    margin: 12px 0 0;
		                    max-width: 900px;
		                    color: rgba(255, 255, 255, 0.88);
		                    line-height: 1.7;
		                }
		                .pill-row {
		                    display: flex;
		                    gap: 10px;
		                    flex-wrap: wrap;
		                    margin-top: 18px;
		                }
		                .pill {
		                    background: rgba(255, 255, 255, 0.14);
		                    border: 1px solid rgba(255, 255, 255, 0.18);
		                    color: #fff;
		                    padding: 8px 12px;
		                    border-radius: 999px;
		                    font-size: 12px;
		                    font-weight: 700;
		                }
		                .grid {
		                    display: grid;
		                    grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
		                    gap: 16px;
		                    margin: 24px 0;
		                }
		                .card {
		                    background: #fff;
		                    border: 1px solid #e2e8f0;
		                    border-radius: 20px;
		                    padding: 18px;
		                    box-shadow: 0 8px 24px rgba(15, 23, 42, 0.04);
		                }
		                .card h3 {
		                    margin: 0 0 8px;
		                    font-size: 13px;
		                    letter-spacing: 0.08em;
		                    text-transform: uppercase;
		                    color: #64748b;
		                }
		                .card p {
		                    margin: 0;
		                    line-height: 1.65;
		                }
		                .section {
		                    margin-top: 24px;
		                }
		                .section h2 {
		                    margin: 0 0 12px;
		                    font-size: 22px;
		                }
		                .card-list {
		                    display: grid;
		                    grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
		                    gap: 14px;
		                }
		                .item {
		                    border: 1px solid #e2e8f0;
		                    border-radius: 18px;
		                    padding: 16px;
		                    background: #ffffff;
		                }
		                .item strong {
		                    display: block;
		                    margin-bottom: 6px;
		                }
		                .item small {
		                    color: #64748b;
		                    display: block;
		                    margin-top: 8px;
		                    line-height: 1.6;
		                }
		                .actions {
		                    display: flex;
		                    gap: 12px;
		                    flex-wrap: wrap;
		                    margin-top: 28px;
		                }
		                .btn {
		                    display: inline-flex;
		                    align-items: center;
		                    justify-content: center;
		                    padding: 14px 20px;
		                    border-radius: 999px;
		                    text-decoration: none;
		                    font-weight: 700;
		                    border: none;
		                    cursor: pointer;
		                }
		                .btn-primary {
		                    background: #0f172a;
		                    color: #fff;
		                }
		                .btn-secondary {
		                    background: #fff;
		                    color: #0f172a;
		                    border: 1px solid #cbd5e1;
		                }
		            </style>
		        </head>
		        <body>
		            <div class="author-shell">
		                <div class="hero">
		                    <div class="pill-row">
		                        <span class="pill">Authoring Mode</span>
		                        <span class="pill">SCORM %s</span>
		                        <span class="pill">Lessons: %s</span>
		                        <span class="pill">Quizzes: %s</span>
		                        <span class="pill">Assets: %s</span>
		                    </div>
		                    <h1>%s</h1>
		                    <p>%s</p>
		                </div>

		                <div class="grid">
		                    <div class="card">
		                        <h3>Manifest Title</h3>
		                        <p>%s</p>
		                    </div>
		                    <div class="card">
		                        <h3>Launch File</h3>
		                        <p>%s</p>
		                    </div>
		                    <div class="card">
		                        <h3>Author</h3>
		                        <p>%s</p>
		                    </div>
		                    <div class="card">
		                        <h3>Organization</h3>
		                        <p>%s</p>
		                    </div>
		                </div>

		                <div class="section">
		                    <h2>Lessons</h2>
		                    <div class="card-list">%s</div>
		                </div>

		                <div class="section">
		                    <h2>Quizzes</h2>
		                    <div class="card-list">%s</div>
		                </div>

		                <div class="section">
		                    <h2>Assets</h2>
		                    <div class="card-list">%s</div>
		                </div>

<div class="actions">
                    <button class="btn btn-primary" type="button" onclick="markComplete()">Mark Complete</button>
                    <a class="btn btn-secondary" href="/api/v1/scorm-content/%s/download">Download ZIP</a>
                </div>
            </div>

            <script>
                %s
                window.__xapiTracker = window.__xapiTracker || { send: function() {} };
                window.onload = function() {
                    if (window.SCORM_API) {
                        SCORM_API.initialize();
                        SCORM_API.setStatus("incomplete");
                    }
                    window.__xapiTracker.send("launched");
                };

                function markComplete() {
                    if (window.SCORM_API) {
                        SCORM_API.setScore(100, 0, 100);
                        SCORM_API.setStatus("passed");
                        SCORM_API.commit();
                        SCORM_API.terminate();
                    }
                    window.__xapiTracker.send("completed", { completion: true, success: true, scoreScaled: 1.0 });
                }
                window.addEventListener("beforeunload", function() { window.__xapiTracker.send("terminated"); });
            </script>
        </body>
        </html>
        """.formatted(
			escapeXml(draft.title()),
			scormVersion,
			lessonCount,
			quizCount,
			assetCount,
			escapeXml(draft.title()),
			escapeXml(draft.description()),
			manifestTitle,
			escapeXml(draft.launchFile() != null ? draft.launchFile() : "content/index.html"),
			escapeXml(content.getAuthorName()),
			escapeXml(content.getOrganization()),
			lessonsHtml,
			quizzesHtml,
			assetsHtml,
			content.getId(),
			buildScormApiJs(content.getScormVersion()),
			xapiTrackerScriptBuilder.build(
					content.getId(),
					content.getPackageVersion() != null ? content.getPackageVersion() : 1,
					UUID.randomUUID(),
					null,
					content.getTitle())
		);
	}

	// Build the full SCORM ZIP
	public byte[] buildScormZip(ScormContent content) {
		return buildScormZip(content, null);
	}

	// Build the full SCORM ZIP with registration for xAPI tracking
	public byte[] buildScormZip(ScormContent content, ScormRegistration registration) {
		if (registration == null) {
			throw new BadRequestException("A SCORM registration is required to build a trackable package");
		}
		try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
		     ZipOutputStream zos = new ZipOutputStream(baos)) {
			if (isZipFile(content.getUploadPackages())) {
				log.info("Stored package is already a ZIP. Returning original archive bytes for: {}", content.getTitle());
				return downloadFromStorage(content.getUploadPackages());
			}

			// Portable SCORM 1.2 package. Schema XSD files are intentionally omitted:
			// shipping stub XSDs breaks validators; most LMS accept packages without bundled schemas.
			String manifest = buildManifest(content);
			addZipEntry(zos, "imsmanifest.xml", manifest.getBytes());

			String launcherHtml = buildLegacyLaunchHtml(content);
			addZipEntry(zos, "content/index.html", launcherHtml.getBytes());

			byte[] contentBytes = downloadFromStorage(content.getUploadPackages());
			String contentFileName = resolveContentFileName(content);
			addZipEntry(zos, "content/" + contentFileName, contentBytes);

			addZipEntry(zos, "content/styles.css", scormPortableRuntime.buildStyles().getBytes());
			addZipEntry(zos, "content/scorm_api.js", scormPortableRuntime.buildApiJs(
					content.getScormVersion() != null ? content.getScormVersion() : ScormVersionType.SCORM_12
			).getBytes());

			String trackerScript = xapiTrackerScriptBuilder.build(
					content.getId(),
					content.getPackageVersion() != null ? content.getPackageVersion() : 1,
					registration.getId(),
					registration.getIngestToken(),
					content.getTitle()
			);
			addZipEntry(zos, "content/xapi-tracker.js", trackerScript.getBytes());

			zos.finish();
			log.info("SCORM ZIP built successfully for: {}", content.getTitle());
			return baos.toByteArray();
		} catch (Exception e) {
			log.error("Failed to build SCORM ZIP for id: {}", content.getId(), e);
			throw new BadRequestException("Failed to build SCORM package: " + e.getMessage());
		}
	}

	// imsmanifest.xml
	private String buildManifest(ScormContent content) {
		String identifier = "ELEVATE_" + content.getId().toString().replace("-", "").toUpperCase();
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
		                    <file href="content/xapi-tracker.js"/>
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
				content.getPackageVersion() != null ? String.valueOf(content.getPackageVersion()) : "1.0",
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

	// Legacy in-browser launch page for non-ZIP content
	private String buildLegacyLaunchHtml(ScormContent content) {
		String contentFile = resolveContentFileName(content);
		boolean isVideo = isVideoFile(content.getUploadPackages());
		boolean isPdf = isPdfFile(content.getUploadPackages());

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
		            <script src="xapi-tracker.js"></script>
		        </head>
		        <body>
		            <div class="shell">
		                <div class="hero">
		                    <h1>%s</h1>
		                    <p>By %s</p>
		                </div>

		                <div class="panel">
		                    %s
		                </div>

		                <div class="actions">
		                    <button type="button" onclick="markComplete()" id="completeBtn">
		                        Mark as Complete
		                    </button>
		                </div>
		                <div id="status-text" class="status">Not Started</div>
		            </div>

		            <script>
		                window.onload = function() {
		                    SCORM_API.initialize();
		                    SCORM_API.setStatus("incomplete");
		                    SCORM_API.commit();
		                    document.getElementById("status-text").innerText = "In Progress";
		                    if (window.__xapiTracker) {
		                        window.__xapiTracker.send("initialized");
		                    }
		                };

		                function onContentComplete() {
		                    document.getElementById("status-text").innerText = "Content Loaded";
		                    if (window.__xapiTracker) {
		                        window.__xapiTracker.send("progressed", { progress: 100 });
		                    }
		                }

		                function markComplete() {
		                    SCORM_API.setScore(100, 0, 100);
		                    SCORM_API.setStatus("passed");
		                    SCORM_API.commit();
		                    SCORM_API.terminate("logout");
		                    document.getElementById("status-text").innerText = "Completed";
		                    document.getElementById("completeBtn").disabled = true;
		                    if (window.__xapiTracker) {
		                        window.__xapiTracker.sendCompletion({ score: { scaled: 1.0, raw: 100, min: 0, max: 100 } });
		                    }
		                }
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

	// ZIP import launch page
	private String buildZipLaunchHtml(ScormContent content, ScormManifestResponseDto manifest) {
		String launchDescription = manifest != null && manifest.description() != null && !manifest.description().isBlank()
				? escapeXml(manifest.description())
				: escapeXml(content.getDescription());
		String launchAssetPath = manifest != null && manifest.launchFile() != null && !manifest.launchFile().isBlank()
				? manifest.launchFile()
				: content.getLaunchFile();
		String launchAssetUrl = launchAssetPath != null && !launchAssetPath.isBlank()
				? buildPackageAssetUrl(content.getId(), launchAssetPath)
				: "";
		String launchPreviewHtml = !launchAssetUrl.isBlank()
				? """
				        <div style="margin-top: 28px;">
				            <div style="display:flex; align-items:end; justify-content:space-between; gap:16px; margin-bottom: 12px; flex-wrap: wrap;">
				                <div>
				                    <h2 style="margin: 0; font-size: 20px; color: #0f172a;">Launch Preview</h2>
				                    <p style="margin-top: 6px; color: #64748b;">The actual launch file is rendered below using the package's original folder structure.</p>
				                </div>
				                <a class="secondary-btn" href="%s" target="_blank" rel="noopener noreferrer">Open launch file</a>
				            </div>
				            <div style="border: 1px solid #e2e8f0; border-radius: 20px; overflow: hidden; background: #fff;">
				                <iframe
				                        src="%s"
				                        title="%s launch preview"
				                        style="width: 100%%; height: 820px; border: 0; display: block; background: #fff;"
				                        sandbox="allow-same-origin allow-scripts allow-forms allow-popups allow-modals">
				                </iframe>
				            </div>
				        </div>
				        """.formatted(launchAssetUrl, launchAssetUrl, escapeXml(content.getTitle()))
				: """
				        <div style="margin-top: 28px; padding: 18px; border-radius: 18px; background: #fff7ed; border: 1px solid #fdba74; color: #9a3412;">
				            Launch file not detected in the manifest. The package can still be downloaded, but live preview is unavailable until a valid launch resource is detected.
				        </div>
				        """;

		return """
		        <!DOCTYPE html>
		        <html lang="en">
		        <head>
		            <meta charset="UTF-8"/>
		            <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
		            <title>%s</title>
		            <link rel="stylesheet" href="styles.css"/>
		            <style>
		                body {
		                    margin: 0;
		                    font-family: Inter, Arial, sans-serif;
		                    background: #f8fafc;
		                    color: #0f172a;
		                }
		                .zip-shell {
		                    max-width: 1100px;
		                    margin: 48px auto;
		                    padding: 32px;
		                    background: #fff;
		                    border-radius: 24px;
		                    box-shadow: 0 24px 60px rgba(15, 23, 42, 0.12);
		                    border: 1px solid #e2e8f0;
		                }
		                .zip-badge {
		                    display: inline-flex;
		                    align-items: center;
		                    gap: 8px;
		                    background: #e0f2fe;
		                    color: #075985;
		                    padding: 6px 12px;
		                    border-radius: 999px;
		                    font-size: 12px;
		                    font-weight: 700;
		                    letter-spacing: 0.08em;
		                    text-transform: uppercase;
		                }
		                .notice {
		                    margin-top: 18px;
		                    padding: 16px 18px;
		                    background: #eff6ff;
		                    border: 1px solid #bfdbfe;
		                    border-radius: 16px;
		                    color: #1e3a8a;
		                }
		                .zip-shell iframe {
		                    background: #fff;
		                }
		                .launch-header {
		                    display: flex;
		                    align-items: start;
		                    justify-content: space-between;
		                    gap: 18px;
		                    flex-wrap: wrap;
		                }
		                .launch-title {
		                    margin: 14px 0 8px;
		                    font-size: 34px;
		                    line-height: 1.1;
		                }
		                .launch-copy {
		                    margin: 0;
		                    max-width: 880px;
		                    color: #475569;
		                    line-height: 1.7;
		                }
		                .launch-link {
		                    display: inline-flex;
		                    align-items: center;
		                    justify-content: center;
		                    gap: 10px;
		                    padding: 14px 22px;
		                    border-radius: 999px;
		                    text-decoration: none;
		                    font-weight: 700;
		                    background: #f8fafc;
		                    color: #0f172a;
		                    border: 1px solid #cbd5e1;
		                    white-space: nowrap;
		                }
		                .secondary-btn {
		                    display: inline-flex;
		                    align-items: center;
		                    justify-content: center;
		                    gap: 10px;
		                    padding: 14px 22px;
		                    border-radius: 999px;
		                    text-decoration: none;
		                    font-weight: 700;
		                    background: #f8fafc;
		                    color: #0f172a;
		                    border: 1px solid #cbd5e1;
		                    white-space: nowrap;
		                }
		                .launch-preview {
		                    margin-top: 24px;
		                    padding: 16px;
		                    border: 1px solid #e2e8f0;
		                    border-radius: 24px;
		                    background: #fff;
		                }
		                .launch-preview iframe {
		                    width: 100%%;
		                    height: 860px;
		                    border: 0;
		                    display: block;
		                    background: #fff;
		                }
		            </style>
		        </head>
		        <body>
		            <div class="zip-shell">
		                <span class="zip-badge">SCORM ZIP Package</span>
		                <div class="launch-header">
		                    <div>
		                        <h1 class="launch-title">%s</h1>
		                        <p class="launch-copy">
		                            %s
		                        </p>
		                    </div>
		                    <a class="launch-link" href="%s" target="_blank" rel="noopener noreferrer">Open launch file</a>
		                </div>

		                <div class="notice">
		                    The package is being rendered from the original archive structure so relative assets and
		                    multi-page navigation behave like a standards-based SCORM player.
		                </div>

		                %s
		            </div>

		            <script>
		                %s
		                window.onload = function() {
		                    if (window.SCORM_API) {
		                        SCORM_API.initialize();
		                        SCORM_API.setStatus("incomplete");
		                        SCORM_API.commit();
		                    }
		                };
		            </script>
		        </body>
		        </html>
		        """.formatted(
				escapeXml(content.getTitle()),
				escapeXml(content.getTitle()),
				launchDescription != null && !launchDescription.isBlank()
					? launchDescription
					: "This package was imported as a SCORM ZIP and is rendered from its original archive structure.",
				launchAssetUrl.isBlank() ? "#" : launchAssetUrl,
				launchPreviewHtml,
				buildScormApiJs(content.getScormVersion())
		);
	}

	private String renderResourceRows(ScormManifestResponseDto manifest) {
		if (manifest == null || manifest.resources() == null || manifest.resources().isEmpty()) {
			return """
			        <tr>
			            <td colspan="4" style="color:#64748b;">No manifest resources detected.</td>
			        </tr>
			        """;
		}

		StringBuilder rows = new StringBuilder();
		for (ScormManifestResourceResponseDto resource : manifest.resources()) {
			rows.append("""
			        <tr>
			            <td>%s</td>
			            <td>%s</td>
			            <td>%s</td>
			            <td>%s</td>
			        </tr>
			        """.formatted(
					escapeXml(resource.title() != null ? resource.title() : "Untitled"),
					escapeXml(resource.href() != null ? resource.href() : "Not set"),
					escapeXml(resource.scormType() != null ? resource.scormType() : resource.resourceType() != null ? resource.resourceType() : "unknown"),
					resource.launchable() ? "Launchable" : "Dependency"
			));
		}
		return rows.toString();
	}

	// SCORM API bridge — shared portable runtime
	private String buildScormApiJs(ScormVersionType scormVersion) {
		return scormPortableRuntime.buildApiJs(
				scormVersion != null ? scormVersion : ScormVersionType.SCORM_12
		);
	}

	private String buildPackageAssetUrl(java.util.UUID contentId, String assetPath) {
		return "/api/v1/scorm-content/" + contentId + "/assets/" + encodePath(assetPath);
	}

	private String encodePath(String path) {
		if (path == null || path.isBlank()) {
			return "";
		}

		return java.util.Arrays.stream(path.replace("\\", "/").trim().split("/"))
				.filter(segment -> !segment.isBlank())
				.map(segment -> java.net.URLEncoder.encode(segment, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20"))
				.reduce((left, right) -> left + "/" + right)
				.orElse("");
	}

	private void addZipEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
		ZipEntry entry = new ZipEntry(name);
		zos.putNextEntry(entry);
		zos.write(data);
		zos.closeEntry();
	}

	private byte[] downloadFromStorage(String url) {
		try {
			return minioConfig.downloadBytes(url);
		} catch (BadRequestException e) {
			throw e;
		} catch (Exception e) {
			throw new BadRequestException("Failed to download content from storage: " + e.getMessage());
		}
	}

	private String renderDraftLessonCards(ScormDraftResponseDto draft) {
		if (draft.lessons() == null || draft.lessons().isEmpty()) {
			return "<div class=\"item\">No lessons authored yet.</div>";
		}
		StringBuilder html = new StringBuilder();
		for (int i = 0; i < draft.lessons().size(); i++) {
			ScormDraftLessonRequestDto lesson = draft.lessons().get(i);
			html.append("""
			        <div class="item">
			            <strong>%s</strong>
			            <div>%s</div>
			            <small>%s</small>
			        </div>
			        """.formatted(
					escapeXml(lesson.title() != null ? lesson.title() : "Lesson " + (i + 1)),
					escapeXml(normalizeMarkup(lesson.summary()).isBlank()
							? "No summary provided."
							: normalizeMarkup(lesson.summary())),
					normalizeMarkup(lesson.contentHtml()).isBlank()
							? "No body content provided."
							: escapeXml(normalizeMarkup(lesson.contentHtml()))
			));
		}
		return html.toString();
	}

	private String renderDraftQuizCards(ScormDraftResponseDto draft) {
		if (draft.quizzes() == null || draft.quizzes().isEmpty()) {
			return "<div class=\"item\">No quizzes authored yet.</div>";
		}
		StringBuilder html = new StringBuilder();
		for (int i = 0; i < draft.quizzes().size(); i++) {
			ScormDraftQuizRequestDto quiz = draft.quizzes().get(i);
			html.append("""
			        <div class="item">
			            <strong>%s</strong>
			            <div>Passing score: %s</div>
			            <small>%s</small>
			        </div>
			        """.formatted(
					escapeXml(quiz.title() != null ? quiz.title() : "Quiz " + (i + 1)),
					quiz.passingScore() != null ? quiz.passingScore() : 80,
					quiz.description() != null && !quiz.description().isBlank()
							? escapeXml(quiz.description())
							: "No quiz description provided."
			));
		}
		return html.toString();
	}

	private String renderDraftAssetCards(ScormDraftResponseDto draft) {
		if (draft.assets() == null || draft.assets().isEmpty()) {
			return "<div class=\"item\">No assets authored yet.</div>";
		}
		StringBuilder html = new StringBuilder();
		for (int i = 0; i < draft.assets().size(); i++) {
			ScormDraftAssetRequestDto asset = draft.assets().get(i);
			html.append("""
			        <div class="item">
			            <strong>%s</strong>
			            <div>%s</div>
			            <small>%s</small>
			        </div>
			        """.formatted(
					escapeXml(asset.assetName() != null ? asset.assetName() : "Asset " + (i + 1)),
					escapeXml(asset.mimeType() != null ? asset.mimeType() : "application/octet-stream"),
					asset.description() != null && !asset.description().isBlank()
							? escapeXml(asset.description())
							: "No asset description provided."
			));
		}
		return html.toString();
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

	private boolean isZipFile(String url) {
		if (url == null) return false;
		String lower = url.toLowerCase();
		return lower.contains(".zip") || lower.contains("format=zip") || lower.contains("/zip/");
	}

	private String escapeXml(String input) {
		if (input == null) return "";
		return input.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;")
				.replace("'", "&apos;");
	}

	private String escapeHtml(String input) {
		return escapeXml(input);
	}

	private String normalizeMarkup(String value) {
		if (value == null || value.isBlank()) {
			return "";
		}
		return decodeHtmlEntities(value)
				.replaceAll("(?s)<[^>]*>", " ")
				.replaceAll("\\s+", " ")
				.trim();
	}

	private String decodeHtmlEntities(String value) {
		if (value == null || value.isBlank()) {
			return "";
		}
		return value
				.replace("&nbsp;", " ")
				.replace("&amp;", "&")
				.replace("&lt;", "<")
				.replace("&gt;", ">")
				.replace("&quot;", "\"")
				.replace("&#39;", "'");
	}
}
