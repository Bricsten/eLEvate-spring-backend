package com.scorm.elevate.utils.scormPackageBuilder;

import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.dtos.scormContent.ScormManifestResponseDto;
import com.scorm.elevate.dtos.scormContent.ScormManifestResourceResponseDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftAssetRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftLessonRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftQuizRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftResponseDto;
import com.scorm.elevate.enums.ScormVersionType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Slf4j
@Component
public class ScormPackageBuilder {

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
		                window.onload = function() {
		                    if (window.SCORM_API) {
		                        SCORM_API.initialize();
		                        SCORM_API.setStatus("incomplete");
		                    }
		                };

		                function markComplete() {
		                    if (window.SCORM_API) {
		                        SCORM_API.setScore(100, 0, 100);
		                        SCORM_API.setStatus("passed");
		                        SCORM_API.commit();
		                        SCORM_API.terminate();
		                    }
		                }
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
				buildScormApiJs(content.getScormVersion())
		);
	}

	// Build the full SCORM ZIP
	public byte[] buildScormZip(ScormContent content) {
		try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
		     ZipOutputStream zos = new ZipOutputStream(baos)) {
			if (isZipFile(content.getUploadPackages())) {
				log.info("Stored package is already a ZIP. Returning original archive bytes for: {}", content.getTitle());
				return downloadFromUrl(content.getUploadPackages());
			}

			// 1. Add imsmanifest.xml
			String manifest = buildManifest(content);
			addZipEntry(zos, "imsmanifest.xml", manifest.getBytes());

			// 2. Add the SCORM schema files (required by SCORM 1.2 spec)
			addZipEntry(zos, "adlcp_rootv1p2.xsd", scorm12Schema());
			addZipEntry(zos, "imscp_rootv1p1p2.xsd", imsCpSchema());
			addZipEntry(zos, "ims_xml.xsd", imsXmlSchema());

			// 3. Add launcher index.html that embeds the content
			String launcherHtml = buildLegacyLaunchHtml(content);
			addZipEntry(zos, "content/index.html", launcherHtml.getBytes());

			// 4. Add the actual content file downloaded from Cloudinary
			byte[] contentBytes = downloadFromUrl(content.getUploadPackages());
			String contentFileName = resolveContentFileName(content);
			addZipEntry(zos, "content/" + contentFileName, contentBytes);

			// 5. Add a basic styles.css
			addZipEntry(zos, "content/styles.css", buildStyles().getBytes());

			// 6. Add the SCORM API JavaScript bridge
			addZipEntry(zos, "content/scorm_api.js", buildScormApiJs(content.getScormVersion()).getBytes());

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
		            <script>
		                %s
		            </script>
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
		                window.onload = function() {
		                    SCORM_API.initialize();
		                    SCORM_API.setStatus("incomplete");
		                    document.getElementById("status-text").innerText = "In Progress";
		                };

		                function onContentComplete() {
		                    document.getElementById("status-text").innerText = "Content Loaded";
		                }

		                function markComplete() {
		                    SCORM_API.setScore(100, 0, 100);
		                    SCORM_API.setStatus("passed");
		                    SCORM_API.commit();
		                    SCORM_API.terminate();
		                    document.getElementById("status-text").innerText = "Completed";
		                    document.querySelector(".complete-btn").disabled = true;
		                }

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
				buildScormApiJs(content.getScormVersion()),
				contentEmbed
		);
	}

	// ZIP import launch page
	private String buildZipLaunchHtml(ScormContent content, ScormManifestResponseDto manifest) {
		String downloadUrl = "/api/v1/scorm-content/" + content.getId() + "/download";
		String manifestId = manifest != null && manifest.identifier() != null
				? escapeXml(manifest.identifier())
				: content.getManifestIdentifier() != null ? escapeXml(content.getManifestIdentifier()) : "Not detected";
		String launchFile = manifest != null && manifest.launchFile() != null
				? escapeXml(manifest.launchFile())
				: content.getLaunchFile() != null ? escapeXml(content.getLaunchFile()) : "Not detected";
		String resourceCount = manifest != null && manifest.resourceCount() != null
				? String.valueOf(manifest.resourceCount())
				: content.getResourceCount() != null ? String.valueOf(content.getResourceCount()) : "0";
		String scormVersion = content.getScormVersion() != null ? escapeXml(content.getScormVersion().name()) : "SCORM_12";
		String manifestTitle = manifest != null && manifest.title() != null ? escapeXml(manifest.title()) : escapeXml(content.getTitle());
		String manifestDescription = manifest != null && manifest.description() != null ? escapeXml(manifest.description()) : escapeXml(content.getDescription());
		String rawManifest = manifest != null && manifest.rawManifestXml() != null ? escapeXml(manifest.rawManifestXml()) : "";
		String resourceRows = renderResourceRows(manifest);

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
		                    max-width: 980px;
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
		                .zip-grid {
		                    display: grid;
		                    grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
		                    gap: 16px;
		                    margin: 24px 0;
		                }
		                .zip-card {
		                    background: #f8fafc;
		                    border: 1px solid #e2e8f0;
		                    border-radius: 18px;
		                    padding: 18px;
		                }
		                .zip-card h3 {
		                    margin: 0 0 8px;
		                    font-size: 13px;
		                    letter-spacing: 0.08em;
		                    text-transform: uppercase;
		                    color: #64748b;
		                }
		                .zip-card p {
		                    margin: 0;
		                    color: #0f172a;
		                    font-size: 15px;
		                    line-height: 1.5;
		                    word-break: break-word;
		                }
		                .zip-actions {
		                    display: flex;
		                    gap: 14px;
		                    flex-wrap: wrap;
		                    margin-top: 28px;
		                }
		                .primary-btn, .secondary-btn {
		                    display: inline-flex;
		                    align-items: center;
		                    justify-content: center;
		                    gap: 10px;
		                    padding: 14px 22px;
		                    border-radius: 999px;
		                    text-decoration: none;
		                    font-weight: 700;
		                    transition: transform 0.2s ease, box-shadow 0.2s ease;
		                }
		                .primary-btn {
		                    background: linear-gradient(135deg, #0f172a, #1d4ed8);
		                    color: #fff;
		                    box-shadow: 0 16px 32px rgba(29, 78, 216, 0.25);
		                }
		                .secondary-btn {
		                    background: #f8fafc;
		                    color: #0f172a;
		                    border: 1px solid #cbd5e1;
		                    cursor: pointer;
		                }
		                .primary-btn:hover, .secondary-btn:hover {
		                    transform: translateY(-1px);
		                }
		                .notice {
		                    margin-top: 18px;
		                    padding: 16px 18px;
		                    background: #eff6ff;
		                    border: 1px solid #bfdbfe;
		                    border-radius: 16px;
		                    color: #1e3a8a;
		                }
		                .resource-table {
		                    width: 100%;
		                    border-collapse: collapse;
		                    margin-top: 16px;
		                    overflow: hidden;
		                    border-radius: 16px;
		                    border: 1px solid #e2e8f0;
		                }
		                .resource-table th, .resource-table td {
		                    padding: 12px 14px;
		                    text-align: left;
		                    font-size: 14px;
		                    vertical-align: top;
		                }
		                .resource-table th {
		                    background: #f8fafc;
		                    color: #475569;
		                    text-transform: uppercase;
		                    letter-spacing: 0.06em;
		                    font-size: 11px;
		                }
		                .resource-table tr + tr td {
		                    border-top: 1px solid #e2e8f0;
		                }
		                .manifest-block {
		                    margin-top: 18px;
		                    background: #0f172a;
		                    color: #e2e8f0;
		                    border-radius: 18px;
		                    padding: 18px;
		                }
		                .manifest-block summary {
		                    cursor: pointer;
		                    font-weight: 700;
		                    list-style: none;
		                }
		                .manifest-block pre {
		                    white-space: pre-wrap;
		                    word-break: break-word;
		                    margin-top: 14px;
		                    font-size: 12px;
		                    line-height: 1.7;
		                    color: #cbd5e1;
		                }
		            </style>
		        </head>
		        <body>
		            <div class="zip-shell">
		                <span class="zip-badge">SCORM ZIP Package</span>
		                <h1 style="margin: 18px 0 10px; font-size: 34px; line-height: 1.1;">%s</h1>
		                <p style="margin: 0; color: #475569; font-size: 16px; line-height: 1.7;">
		                    This package was imported as a SCORM ZIP. Use the buttons below to download the package
		                    for an external LMS or review the manifest metadata detected during import.
		                </p>

		                <div style="margin-top: 16px; padding: 16px 18px; background: #f8fafc; border: 1px solid #e2e8f0; border-radius: 18px;">
		                    <div style="font-size: 12px; letter-spacing: 0.08em; text-transform: uppercase; color: #64748b; font-weight: 700;">Detected Manifest Title</div>
		                    <div style="margin-top: 6px; font-size: 18px; font-weight: 700; color: #0f172a;">%s</div>
		                    <div style="margin-top: 8px; color: #475569; line-height: 1.7;">%s</div>
		                </div>

		                <div class="zip-grid">
		                    <div class="zip-card">
		                        <h3>Manifest</h3>
		                        <p>%s</p>
		                    </div>
		                    <div class="zip-card">
		                        <h3>Launch File</h3>
		                        <p>%s</p>
		                    </div>
		                    <div class="zip-card">
		                        <h3>Resources</h3>
		                        <p>%s file(s)</p>
		                    </div>
		                    <div class="zip-card">
		                        <h3>SCORM Version</h3>
		                        <p>%s</p>
		                    </div>
		                </div>

		                <div>
		                    <h2 style="margin: 4px 0 0; font-size: 20px; color: #0f172a;">Package Resources</h2>
		                    <p style="margin-top: 6px; color: #64748b;">These are the manifest resources detected in the uploaded archive.</p>
		                    <table class="resource-table">
		                        <thead>
		                            <tr>
		                                <th>Title</th>
		                                <th>Href</th>
		                                <th>Type</th>
		                                <th>Status</th>
		                            </tr>
		                        </thead>
		                        <tbody>
		                            %s
		                        </tbody>
		                    </table>
		                </div>

		                <details class="manifest-block">
		                    <summary>View raw manifest XML</summary>
		                    <pre>%s</pre>
		                </details>

		                <div class="zip-actions">
		                    <a class="primary-btn" href="%s">Download ZIP</a>
		                    <button class="secondary-btn" type="button" onclick="markComplete()">Mark Complete</button>
		                </div>

		                <div class="notice">
		                    Imported packages are distributed as downloadable SCORM archives. If you want to run the package
		                    inside eLEvate, upload a legacy playable file or use the package export inside a SCORM-compliant LMS.
		                </div>
		            </div>

		            <script>
		                %s
		                window.onload = function() {
		                    if (window.SCORM_API) {
		                        SCORM_API.initialize();
		                        SCORM_API.setStatus("incomplete");
		                    }
		                };

		                function markComplete() {
		                    if (window.SCORM_API) {
		                        SCORM_API.setScore(100, 0, 100);
		                        SCORM_API.setStatus("passed");
		                        SCORM_API.commit();
		                        SCORM_API.terminate();
		                    }
		                }
		            </script>
		        </body>
		        </html>
		        """.formatted(
				escapeXml(content.getTitle()),
				escapeXml(content.getTitle()),
				manifestTitle,
				manifestDescription,
				manifestId,
				launchFile,
				resourceCount,
				scormVersion,
				resourceRows,
				rawManifest.isBlank() ? "Manifest XML not available." : rawManifest,
				buildScormApiJs(content.getScormVersion()),
				downloadUrl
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

	// SCORM API bridge
	private String buildScormApiJs(ScormVersionType scormVersion) {
		boolean isScorm2004 = scormVersion == ScormVersionType.SCORM_2004;
		String apiObjectName = isScorm2004 ? "API_1484_11" : "API";
		String initializeCall = isScorm2004 ? "Initialize(\"\")" : "LMSInitialize(\"\")";
		String getValueCall = isScorm2004 ? "GetValue(element)" : "LMSGetValue(element)";
		String setValueCall = isScorm2004 ? "SetValue(element, value)" : "LMSSetValue(element, value)";
		String commitCall = isScorm2004 ? "Commit(\"\")" : "LMSCommit(\"\")";
		String terminateCall = isScorm2004 ? "Terminate(\"\")" : "LMSFinish(\"\")";
		String statusElement = isScorm2004 ? "cmi.completion_status" : "cmi.core.lesson_status";
		String scoreRawElement = isScorm2004 ? "cmi.score.raw" : "cmi.core.score.raw";
		String scoreMinElement = isScorm2004 ? "cmi.score.min" : "cmi.core.score.min";
		String scoreMaxElement = isScorm2004 ? "cmi.score.max" : "cmi.core.score.max";
		String locationElement = isScorm2004 ? "cmi.location" : "cmi.core.lesson_location";
		String suspendDataElement = "cmi.suspend_data";
		String learnerNameElement = isScorm2004 ? "cmi.learner_name" : "cmi.core.student_name";

		return """
		        /**
		         * SCORM API Bridge
		         * Communicates with the LMS via %s
		         * Generated by Elevate LMS
		         */
		        var SCORM_API = (function () {

		            var _api = null;
		            var _initialized = false;
		            var _apiName = "%s";
		            var _scorm2004 = %s;

		            function _findAPI(win) {
		                var attempts = 0;
		                while (win[_apiName] == null && attempts <= 7) {
		                    if (win.parent == null || win.parent == win) break;
		                    win = win.parent;
		                    attempts++;
		                }
		                return win[_apiName] || null;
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
		                    var result = api.%s;
		                    _initialized = (result === "true" || result === true);
		                    console.log("SCORM Initialize:", _initialized);
		                    return _initialized;
		                },
		                getValue: function (element) {
		                    var api = _getAPI();
		                    if (!api || !_initialized) return "";
		                    return api.%s;
		                },
		                setValue: function (element, value) {
		                    var api = _getAPI();
		                    if (!api || !_initialized) return false;
		                    var result = api.%s;
		                    return result === "true" || result === true;
		                },
		                commit: function () {
		                    var api = _getAPI();
		                    if (!api || !_initialized) return false;
		                    return api.%s;
		                },
		                terminate: function () {
		                    var api = _getAPI();
		                    if (!api || !_initialized) return false;
		                    var result = api.%s;
		                    _initialized = false;
		                    return result === "true" || result === true;
		                },
		                setStatus: function (status) {
		                    if (_scorm2004) {
		                        var mapped = status;
		                        if (status === "passed" || status === "failed") {
		                            this.setValue("cmi.success_status", status);
		                            mapped = status === "passed" ? "completed" : "incomplete";
		                        }
		                        return this.setValue("%s", mapped);
		                    }
		                    return this.setValue("%s", status);
		                },
		                setScore: function (raw, min, max) {
		                    this.setValue("%s", raw);
		                    this.setValue("%s", min);
		                    this.setValue("%s", max);
		                },
		                setLocation: function (location) {
		                    return this.setValue("%s", location);
		                },
		                getLocation: function () {
		                    return this.getValue("%s");
		                },
		                setSuspendData: function (data) {
		                    return this.setValue("%s", data);
		                },
		                getSuspendData: function () {
		                    return this.getValue("%s");
		                },
		                getStudentName: function () {
		                    return this.getValue("%s");
		                }
		            };
		        })();
		        """.formatted(
				apiObjectName,
				apiObjectName,
				isScorm2004,
				initializeCall,
				getValueCall,
				setValueCall,
				commitCall,
				terminateCall,
				statusElement,
				statusElement,
				scoreRawElement,
				scoreMinElement,
				scoreMaxElement,
				locationElement,
				locationElement,
				suspendDataElement,
				suspendDataElement,
				learnerNameElement
		);
	}

	// Basic CSS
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

	private byte[] scorm12Schema() {
		return "<!-- ADL SCORM 1.2 Schema -->".getBytes();
	}

	private byte[] imsCpSchema() {
		return "<!-- IMS Content Packaging Schema -->".getBytes();
	}

	private byte[] imsXmlSchema() {
		return "<!-- IMS XML Schema -->".getBytes();
	}

	private void addZipEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
		ZipEntry entry = new ZipEntry(name);
		zos.putNextEntry(entry);
		zos.write(data);
		zos.closeEntry();
	}

	private byte[] downloadFromUrl(String url) {
		try {
			HttpClient client = HttpClient.newBuilder()
					.followRedirects(HttpClient.Redirect.ALWAYS)
					.build();
			HttpRequest request = HttpRequest.newBuilder()
					.uri(URI.create(url))
					.GET()
					.build();
			HttpResponse<byte[]> response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
			if (response.statusCode() < 200 || response.statusCode() >= 300) {
				throw new BadRequestException("Failed to download content. HTTP status: " + response.statusCode());
			}
			return response.body();
		} catch (Exception e) {
			throw new BadRequestException("Failed to download content from Cloudinary: " + e.getMessage());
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
					escapeXml(lesson.summary() != null ? lesson.summary() : "No summary provided."),
					lesson.contentHtml() != null && !lesson.contentHtml().isBlank()
							? escapeHtml(lesson.contentHtml())
							: "No body content provided."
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
}
