package com.scorm.elevate.service.chatService;

import java.util.regex.Pattern;

/**
 * Turns authored lesson HTML into the text a model should read.
 *
 * <p>Lesson content is written in a rich-text editor, so it arrives as markup.
 * Passing that through raw spends most of the budget on tags and inline styles
 * rather than on what the lesson actually says.
 */
final class LessonTextExtractor {

	/** Script and style hold no lesson content, and both can be long. */
	private static final Pattern DROPPED_ELEMENTS =
			Pattern.compile("(?is)<(script|style)[^>]*>.*?</\\1>");

	/** Block ends become line breaks so lists and paragraphs stay legible. */
	private static final Pattern BLOCK_END =
			Pattern.compile("(?i)</(p|div|li|h[1-6]|tr|blockquote|section)>");

	private static final Pattern LINE_BREAK = Pattern.compile("(?i)<br\\s*/?>");
	private static final Pattern LIST_ITEM = Pattern.compile("(?i)<li[^>]*>");
	private static final Pattern ANY_TAG = Pattern.compile("<[^>]+>");
	private static final Pattern BLANK_LINES = Pattern.compile("\\n{3,}");
	private static final Pattern TRAILING_SPACE = Pattern.compile("[ \\t]+\\n");

	private LessonTextExtractor() {
	}

	/**
	 * @param html    authored lesson HTML, possibly null
	 * @param maxChars budget for this lesson's text
	 * @return readable text, truncated on a word boundary, or null when empty
	 */
	static String toPlainText(String html, int maxChars) {
		if (html == null || html.isBlank()) {
			return null;
		}

		String text = DROPPED_ELEMENTS.matcher(html).replaceAll(" ");
		text = LINE_BREAK.matcher(text).replaceAll("\n");
		text = LIST_ITEM.matcher(text).replaceAll("\n- ");
		text = BLOCK_END.matcher(text).replaceAll("\n");
		text = ANY_TAG.matcher(text).replaceAll("");

		text = text
				       .replace("&nbsp;", " ")
				       .replace("&amp;", "&")
				       .replace("&lt;", "<")
				       .replace("&gt;", ">")
				       .replace("&quot;", "\"")
				       .replace("&#39;", "'");

		text = TRAILING_SPACE.matcher(text).replaceAll("\n");
		text = BLANK_LINES.matcher(text).replaceAll("\n\n");
		text = text.trim();

		if (text.isEmpty()) {
			return null;
		}

		return truncate(text, maxChars);
	}

	/** Cuts at a word boundary and says so, rather than stopping mid-sentence. */
	private static String truncate(String text, int maxChars) {
		if (text.length() <= maxChars) {
			return text;
		}

		int cut = text.lastIndexOf(' ', maxChars);
		if (cut < maxChars / 2) {
			cut = maxChars;
		}
		return text.substring(0, cut).trim() + "\n[... this lesson continues beyond what is shown here]";
	}
}
