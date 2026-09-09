package com.scorm.elevate.service.aiChatService;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Reading the reply out of a Groq completion used to be four unchecked casts in
 * a row, so any response that was not a successful completion became a
 * ClassCastException or a NullPointerException -- a 500 with a stack trace that
 * named none of the actual causes. The assistant was down for two days behind
 * exactly that kind of opaque failure.
 *
 * <p>These pin the shapes Groq really returns, including the reasoning field the
 * gpt-oss models add alongside the content.
 */
class AiChatServiceReplyTest {

	private static Map<String, Object> completionWith(Map<String, Object> message) {
		return Map.of("choices", List.of(Map.of("index", 0, "message", message)));
	}

	@Test
	void theReplyIsTheAssistantContent() {
		String reply = AiChatService.extractReply(completionWith(
				Map.of("role", "assistant", "content", "A SCORM package is a zipped bundle.")
		));

		assertThat(reply).isEqualTo("A SCORM package is a zipped bundle.");
	}

	@Test
	void theReasoningFieldIsNotMistakenForTheAnswer() {
		// gpt-oss returns its working in a sibling field. Showing that to a learner
		// instead of the answer would be worse than showing nothing.
		String reply = AiChatService.extractReply(completionWith(Map.of(
				"role", "assistant",
				"content", "Photosynthesis converts light into chemical energy.",
				"reasoning", "User wants a one-line definition. Keep it short."
		)));

		assertThat(reply).isEqualTo("Photosynthesis converts light into chemical energy.");
	}

	@Test
	void anEmptyBodyIsReportedRatherThanReturnedAsAnAnswer() {
		assertThatThrownBy(() -> AiChatService.extractReply(null))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("empty response");
	}

	@Test
	void anErrorPayloadIsNotTreatedAsACompletion() {
		// What Groq actually sent while the configured model was decommissioned.
		Map<String, Object> error = Map.of("error", Map.of(
				"message", "The model `llama-3.3-70b-versatile` does not exist or you do not have access to it.",
				"code", "model_not_found"
		));

		assertThatThrownBy(() -> AiChatService.extractReply(error))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("no completion choices");
	}

	@Test
	void anEmptyChoicesListIsReported() {
		assertThatThrownBy(() -> AiChatService.extractReply(Map.of("choices", List.of())))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("no completion choices");
	}

	@Test
	void aChoiceWithoutAMessageIsReported() {
		assertThatThrownBy(() -> AiChatService.extractReply(
				Map.of("choices", List.of(Map.of("index", 0)))
		))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("unexpected shape");
	}

	@Test
	void blankContentIsNotStoredAsTheAssistantsAnswer() {
		// A blank reply used to be saved verbatim, leaving an empty assistant
		// message in the thread and no error anywhere explaining it.
		assertThatThrownBy(() -> AiChatServiceReplyTest.extract("   "))
				.isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("no content");
	}

	private static String extract(String content) {
		return AiChatService.extractReply(completionWith(
				Map.of("role", "assistant", "content", content)
		));
	}
}
