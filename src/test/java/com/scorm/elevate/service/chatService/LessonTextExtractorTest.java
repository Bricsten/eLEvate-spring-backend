package com.scorm.elevate.service.chatService;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The assistant used to be given lesson titles and nothing else, so asked to
 * explain the material it answered from general knowledge or invented something
 * plausible. It now receives the lesson's own words, which means turning the
 * rich-text editor's markup into text worth spending a token budget on.
 */
class LessonTextExtractorTest {

	@Test
	void tagsAreStrippedAndTextSurvives() {
		String html = "<h2>Asset mapping</h2><p>List what you <strong>already have</strong>.</p>";

		String text = LessonTextExtractor.toPlainText(html, 5000);

		assertThat(text).contains("Asset mapping");
		assertThat(text).contains("List what you already have.");
		assertThat(text).doesNotContain("<");
	}

	@Test
	void listsKeepTheirShape() {
		// Run together, a list of steps reads as one sentence and stops being steps.
		String html = "<ul><li>Identify interests</li><li>Compare to roles</li></ul>";

		String text = LessonTextExtractor.toPlainText(html, 5000);

		assertThat(text).contains("- Identify interests");
		assertThat(text).contains("- Compare to roles");
	}

	@Test
	void scriptAndStyleContributeNothing() {
		// Both can be long, and neither is lesson content.
		String html = "<style>.a{color:red}</style><p>Real content</p><script>alert(1)</script>";

		String text = LessonTextExtractor.toPlainText(html, 5000);

		assertThat(text).isEqualTo("Real content");
	}

	@Test
	void entitiesAreDecoded() {
		String text = LessonTextExtractor.toPlainText("<p>Q&amp;A &lt;here&gt; &quot;now&quot;</p>", 5000);

		assertThat(text).isEqualTo("Q&A <here> \"now\"");
	}

	@Test
	void aLongLessonIsCutOnAWordBoundaryAndSaysSo() {
		String html = "<p>" + "word ".repeat(400) + "</p>";

		String text = LessonTextExtractor.toPlainText(html, 200);

		assertThat(text).contains("this lesson continues");
		// Stopping mid-word reads as corruption rather than as a truncation.
		assertThat(text).doesNotContain("wor\n");
	}

	@Test
	void emptyContentIsNullRatherThanAnEmptyBlock() {
		// A heading with nothing under it should not add "Full text of this lesson:"
		// followed by whitespace.
		assertThat(LessonTextExtractor.toPlainText(null, 100)).isNull();
		assertThat(LessonTextExtractor.toPlainText("   ", 100)).isNull();
		assertThat(LessonTextExtractor.toPlainText("<p></p><div>  </div>", 100)).isNull();
	}

	@Test
	void runsOfBlankLinesAreCollapsed() {
		String html = "<p>One</p><p></p><p></p><p></p><p>Two</p>";

		String text = LessonTextExtractor.toPlainText(html, 5000);

		assertThat(text).doesNotContain("\n\n\n");
		assertThat(text).contains("One");
		assertThat(text).contains("Two");
	}
}
