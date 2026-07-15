package com.scorm.elevate.utils.scormViewPageBuilder;
import com.scorm.elevate.dtos.scormContent.ScormManifestResponseDto;
import com.scorm.elevate.entity.scormContent.ScormContent;
import org.springframework.stereotype.Component;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
@Component
public class ScormViewerPageBuilder {

	private static final DateTimeFormatter DISPLAY_DATE =
			DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
					.withZone(ZoneId.systemDefault());

	public enum ContentKind { SCORM_COURSE, VIDEO, PDF, DOCUMENT, AUDIO, UNKNOWN }

	/**
	 * Backwards-compatible overload — no xAPI tracker embedded.
	 * Used by launch/preview paths that don't produce a downloadable zip.
	 */
	public String buildViewerHtml(
			ScormContent content,
			ScormManifestResponseDto manifest,
			String relativeAsset,
			ContentKind kind
	) {
		return buildViewerHtml(content, manifest, relativeAsset, kind, null);
	}

	/**
	 * @param content              the SCORM content entity (title, author, org, tags, etc.)
	 * @param manifest             manifest info if this is a real SCORM zip, else null
	 * @param relativeAsset        path to the actual playable/viewable asset RELATIVE to this
	 *                             html file inside the zip (e.g. "./scorm_doc.pdf" or,
	 *                             for full SCORM courses, the manifest's launch file path)
	 * @param kind                 what kind of asset we are wrapping, drives which embed markup is used
	 * @param trackerScriptRelPath relative path (inside the zip) to an xAPI tracker script to embed,
	 *                             e.g. "./xapi-tracker.js". Pass null to omit tracking entirely
	 *                             (used for in-browser preview/launch where no exported zip exists).
	 */
	public String buildViewerHtml(
			ScormContent content,
			ScormManifestResponseDto manifest,
			String relativeAsset,
			ContentKind kind,
			String trackerScriptRelPath
	) {
		String title = escape(safe(content.getTitle(), "Untitled Package"));
		String description = escape(safe(content.getDescription(), ""));
		String author = escape(safe(content.getAuthorName(), "Unknown"));
		String org = escape(safe(content.getOrganization(), ""));
		String category = content.getCategory() != null ? content.getCategory().toString() : "GENERAL";
		String difficulty = content.getDifficulty() != null ? content.getDifficulty().toString() : "";
		String scormVersion = content.getScormVersion() != null ? content.getScormVersion().toString() : "";
		String duration = content.getEstimatedDuration() != null ? content.getEstimatedDuration() + " min" : "";
		String updated = content.getUpdatedAt() != null ? DISPLAY_DATE.format(content.getUpdatedAt()) : "";
		boolean isFullCourse = kind == ContentKind.SCORM_COURSE;

		String badge = isFullCourse
				? "SCORM " + (scormVersion.isBlank() ? "" : scormVersion)
				: kind.name().replace("_", " ");

		return """
				<!DOCTYPE html>
				<html lang="en">
				<head>
				<meta charset="UTF-8">
				<meta name="viewport" content="width=device-width, initial-scale=1.0">
				<title>%s</title>
				<style>%s</style>
				</head>
				<body>
				<div class="wrap">
				  <header class="topbar">
				    <div class="brand">
				      <span class="brand-mark" aria-hidden="true">%s</span>
				      <span class="brand-name">Elevate</span>
				    </div>
				    <span class="badge">%s</span>
				  </header>

				  <main class="stage">
				    <section class="meta">
				      <h1>%s</h1>
				      <p class="desc">%s</p>
				      <dl class="facts">
				        %s
				        %s
				        %s
				        %s
				      </dl>
				    </section>

				    <section class="viewer" aria-label="Content viewer">
				      %s
				    </section>
				  </main>

				  <footer class="footer">
				    <span>%s</span>
				    <span class="dot">&middot;</span>
				    <span>Updated %s</span>
				  </footer>
				</div>
				%s
				</body>
				</html>
				""".formatted(
				title,
				css(),
				initials(safe(content.getTitle(), "S")),
				escape(badge),
				title,
				description.isBlank() ? "No description provided." : description,
				fact("Author", author),
				fact("Organization", org),
				fact("Difficulty", difficulty),
				fact("Duration", duration),
				embedMarkup(kind, relativeAsset, manifest),
				org.isBlank() ? "Elevate Learning" : org,
				updated.isBlank() ? "recently" : updated,
				trackerScript(trackerScriptRelPath)
		);
	}

	private String trackerScript(String trackerScriptRelPath) {
		if (trackerScriptRelPath == null || trackerScriptRelPath.isBlank()) return "";
		return "<script src=\"" + escape(trackerScriptRelPath) + "\" defer></script>";
	}

	private String fact(String label, String value) {
		if (value == null || value.isBlank()) return "";
		return "<div class=\"fact\"><dt>" + escape(label) + "</dt><dd>" + escape(value) + "</dd></div>";
	}

	private String embedMarkup(ContentKind kind, String relativeAsset, ScormManifestResponseDto manifest) {
		String asset = relativeAsset == null ? "" : escape(relativeAsset);
		return switch (kind) {
			case SCORM_COURSE -> """
					<div class="frame-shell">
					  <iframe class="frame" src="%s" title="Course content" allow="autoplay" loading="lazy"></iframe>
					</div>
					<p class="hint">This preview launches the course exactly as it will appear in your LMS
					(%s resources, entry: <code>%s</code>).</p>
					""".formatted(asset, manifest != null ? manifest.resourceCount() : 0,
					escape(manifest != null ? safe(manifest.launchFile(), asset) : asset));
			case VIDEO -> """
					<video class="media" controls playsinline preload="metadata">
					  <source src="%s">
					  Your browser does not support embedded video. <a href="%s">Download the video</a> instead.
					</video>
					""".formatted(asset, asset);
			case AUDIO -> """
					<div class="audio-shell">
					  <audio class="media-audio" controls preload="metadata">
					    <source src="%s">
					  </audio>
					</div>
					""".formatted(asset);
			case PDF -> """
					<div class="frame-shell">
					  <iframe class="frame" src="%s" title="Document preview" loading="lazy"></iframe>
					</div>
					<p class="hint">If the preview does not render, <a href="%s">open the PDF directly</a>.</p>
					""".formatted(asset, asset);
			case DOCUMENT -> """
					<div class="doc-card">
					  <div class="doc-icon" aria-hidden="true">DOC</div>
					  <p>This file type can't be embedded inline in a browser.</p>
					  <a class="btn" href="%s" download>Open document</a>
					</div>
					""".formatted(asset);
			default -> """
					<div class="doc-card">
					  <p>Preview not available for this file type.</p>
					  <a class="btn" href="%s" download>Download file</a>
					</div>
					""".formatted(asset);
		};
	}

	private String initials(String title) {
		String[] parts = title.trim().split("\\s+");
		StringBuilder sb = new StringBuilder();
		for (String p : parts) {
			if (sb.length() >= 2) break;
			if (!p.isEmpty()) sb.append(Character.toUpperCase(p.charAt(0)));
		}
		return sb.isEmpty() ? "S" : sb.toString();
	}

	private String safe(String v, String fallback) {
		return v == null || v.isBlank() ? fallback : v;
	}

	private String escape(String v) {
		if (v == null) return "";
		return v.replace("&", "&amp;")
				.replace("<", "&lt;")
				.replace(">", "&gt;")
				.replace("\"", "&quot;");
	}

	private String css() {
		return """
				:root{
				  --ink:#14181f; --surface:#1b212b; --surface-2:#232b37;
				  --line:#2e3745; --text:#e9edf2; --text-dim:#9aa7b8;
				  --brass:#c99a4b; --brass-soft:#c99a4b22;
				  --radius:14px;
				  font-size:16px;
				}
				*{box-sizing:border-box;}
				html,body{margin:0;padding:0;}
				body{
				  background:var(--ink);
				  color:var(--text);
				  font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,Helvetica,Arial,sans-serif;
				  line-height:1.5;
				  -webkit-font-smoothing:antialiased;
				}
				.wrap{max-width:960px;margin:0 auto;padding:20px clamp(16px,4vw,32px) 48px;}
				.topbar{
				  display:flex;align-items:center;justify-content:space-between;
				  padding:14px 0;border-bottom:1px solid var(--line);margin-bottom:28px;
				}
				.brand{display:flex;align-items:center;gap:10px;}
				.brand-mark{
				  width:30px;height:30px;border-radius:8px;background:var(--brass);
				  color:var(--ink);font-weight:700;font-size:12px;
				  display:flex;align-items:center;justify-content:center;letter-spacing:.02em;
				}
				.brand-name{font-weight:600;letter-spacing:.02em;color:var(--text-dim);font-size:.85rem;text-transform:uppercase;}
				.badge{
				  font-size:.72rem;font-weight:600;letter-spacing:.06em;text-transform:uppercase;
				  color:var(--brass);background:var(--brass-soft);border:1px solid #c99a4b55;
				  padding:5px 10px;border-radius:999px;
				}
				.meta h1{
				  font-size:clamp(1.5rem,3.2vw,2.1rem);
				  margin:0 0 10px;letter-spacing:-0.01em;
				}
				.desc{color:var(--text-dim);max-width:64ch;margin:0 0 20px;font-size:.98rem;}
				.facts{display:flex;flex-wrap:wrap;gap:10px;margin:0 0 28px;}
				.fact{
				  background:var(--surface);border:1px solid var(--line);border-radius:10px;
				  padding:8px 14px;min-width:120px;
				}
				.fact dt{font-size:.68rem;text-transform:uppercase;letter-spacing:.05em;color:var(--text-dim);margin:0;}
				.fact dd{margin:2px 0 0;font-size:.9rem;font-weight:600;}
				.viewer{margin-top:8px;}
				.frame-shell{
				  border-radius:var(--radius);overflow:hidden;border:1px solid var(--line);
				  background:#000;aspect-ratio:16/10;
				}
				.frame{width:100%;height:100%;border:0;display:block;background:#fff;}
				.media{width:100%;border-radius:var(--radius);border:1px solid var(--line);background:#000;display:block;}
				.audio-shell{
				  background:var(--surface);border:1px solid var(--line);border-radius:var(--radius);
				  padding:24px;
				}
				.media-audio{width:100%;}
				.hint{color:var(--text-dim);font-size:.82rem;margin-top:12px;}
				.hint a{color:var(--brass);}
				.doc-card{
				  background:var(--surface);border:1px solid var(--line);border-radius:var(--radius);
				  padding:40px 24px;text-align:center;
				}
				.doc-icon{
				  width:56px;height:56px;border-radius:12px;background:var(--surface-2);
				  color:var(--brass);font-weight:700;font-size:.8rem;letter-spacing:.05em;
				  display:flex;align-items:center;justify-content:center;margin:0 auto 16px;
				}
				.btn{
				  display:inline-block;margin-top:14px;padding:10px 22px;border-radius:999px;
				  background:var(--brass);color:var(--ink);font-weight:600;text-decoration:none;font-size:.9rem;
				}
				.footer{
				  margin-top:36px;padding-top:16px;border-top:1px solid var(--line);
				  color:var(--text-dim);font-size:.78rem;display:flex;gap:8px;
				}
				.dot{opacity:.5;}
				@media (max-width:560px){
				  .wrap{padding:14px 16px 36px;}
				  .frame-shell{aspect-ratio:4/5;}
				  .facts{gap:8px;}
				  .fact{min-width:100px;padding:7px 10px;}
				}
				""";
	}
}