package com.scorm.elevate.service.chatService;

import com.scorm.elevate.dtos.aiChat.ChatMessageItemResponse;
import com.scorm.elevate.dtos.aiChat.ChatThreadListItemResponse;
import com.scorm.elevate.dtos.aiChat.ChatThreadMessageRequest;
import com.scorm.elevate.dtos.aiChat.ChatThreadResponse;
import com.scorm.elevate.entity.chat.ChatMessage;
import com.scorm.elevate.entity.chat.ChatThread;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.ChatAgentType;
import com.scorm.elevate.enums.ChatMessageRole;
import com.scorm.elevate.enums.ChatSessionStatus;
import com.scorm.elevate.repository.chatRepository.ChatMessageRepository;
import com.scorm.elevate.repository.chatRepository.ChatThreadRepository;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.aiChatService.AiChatService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatConversationService {

    private static final int MAX_HISTORY_MESSAGES = 20;

    /**
     * The chat window renders GitHub-flavoured Markdown and does not render raw
     * HTML, so an answer containing {@code <br>} shows the tag to the learner.
     * Saying so here is cheaper than sanitising it afterwards.
     */
    private static final String FORMATTING_RULES = """

            Format answers as GitHub-flavoured Markdown: headings, bold, bullet and
            numbered lists, tables and fenced code blocks all render. Never use raw
            HTML tags -- they are shown literally rather than rendered. Keep tables
            to a few columns so they stay readable on a phone, and put line breaks
            between rows rather than inside a cell.
            """;

    private final ChatThreadRepository chatThreadRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final AiChatService aiChatService;
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final CourseOutlineService courseOutlineService;

    public List<ChatThreadListItemResponse> listThreads(String userEmail, ChatAgentType agentType) {
        return chatThreadRepository.findByUserEmailAndAgentTypeAndStatusNotOrderByLastMessageAtDesc(
                        userEmail,
                        agentType,
                        ChatSessionStatus.DELETED
                )
                .stream()
                .map(this::toThreadListItemResponse)
                .toList();
    }

    public ChatThreadResponse getThread(UUID threadId, String userEmail, ChatAgentType agentType) {
        ChatThread thread = findAccessibleThread(threadId, userEmail, agentType);
        return toThreadResponse(thread);
    }

    public ChatThreadResponse sendMessage(
            String userEmail,
            ChatAgentType agentType,
            ChatThreadMessageRequest request,
            UUID threadId
    ) {
        String message = request.message().trim();
        if (message.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message is required");
        }

        User user = userRepository.findByEmail(userEmail)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        String userName = resolveUserDisplayName(userEmail);
        ChatThread thread = threadId == null
                ? createThread(user, userName, agentType, request, message)
                : findAccessibleThread(threadId, userEmail, agentType);

        if (thread.getStatus() == ChatSessionStatus.DELETED) {
            throw new ResponseStatusException(HttpStatus.GONE, "This chat has been deleted");
        }

        if (thread.getStatus() == ChatSessionStatus.ARCHIVED) {
            thread.setStatus(ChatSessionStatus.ACTIVE);
        }

        if (thread.getTitle() == null || thread.getTitle().isBlank() || thread.getTitle().startsWith("New Chat")) {
            thread.setTitle(generateThreadTitle(message));
        }

        applyContext(thread, request);
        chatThreadRepository.save(thread);

        ChatMessage userMessage = chatMessageRepository.save(ChatMessage.builder()
                .threadId(thread.getId())
                .role(ChatMessageRole.USER)
                .content(message)
                .build());

        List<ChatMessage> history = loadPromptHistory(thread.getId());
        String systemPrompt = buildSystemPrompt(agentType, userName, request, thread);

        String reply;
        try {
            reply = aiChatService.generateReply(systemPrompt, buildGroqMessages(history));
        } catch (RuntimeException failure) {
            // The question was stored before the model was called, so a failure used
            // to leave it in the thread with nothing under it -- indistinguishable,
            // to the learner, from an assistant that read the question and ignored
            // it. Undo the write so the thread only ever holds exchanges that
            // actually happened, and say plainly that nothing was sent.
            log.error("Assistant reply failed for thread {}: {}", thread.getId(), failure.getMessage());
            chatMessageRepository.delete(userMessage);
            if (threadId == null) {
                chatThreadRepository.delete(thread);
            }
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "The assistant is unavailable right now. Your message was not sent -- please try again."
            );
        }

        chatMessageRepository.save(ChatMessage.builder()
                .threadId(thread.getId())
                .role(ChatMessageRole.ASSISTANT)
                .content(reply)
                .build());

        thread.setLastMessageAt(Instant.now());
        thread.setLastMessagePreview(shorten(reply));
        chatThreadRepository.save(thread);

        return toThreadResponse(thread);
    }

    public ChatThreadResponse archiveThread(UUID threadId, String userEmail, ChatAgentType agentType) {
        ChatThread thread = findAccessibleThread(threadId, userEmail, agentType);
        thread.setStatus(ChatSessionStatus.ARCHIVED);
        chatThreadRepository.save(thread);
        return toThreadResponse(thread);
    }

    public void deleteThread(UUID threadId, String userEmail, ChatAgentType agentType) {
        ChatThread thread = findAccessibleThread(threadId, userEmail, agentType);
        thread.setStatus(ChatSessionStatus.DELETED);
        thread.setLastMessagePreview("Deleted");
        chatThreadRepository.save(thread);
    }

    private ChatThread createThread(
            User user,
            String userName,
            ChatAgentType agentType,
            ChatThreadMessageRequest request,
            String firstMessage
    ) {
        ChatThread thread = ChatThread.builder()
                .userId(user.getId())
                .userEmail(user.getEmail())
                .userName(userName)
                .agentType(agentType)
                .title(generateThreadTitle(firstMessage))
                .status(ChatSessionStatus.ACTIVE)
                .contextType(request.contextType())
                .contextId(request.contextId())
                .contextTitle(request.contextTitle())
                .summary(request.contextSummary())
                .lastMessagePreview(firstMessage)
                .build();

        return chatThreadRepository.save(thread);
    }

    private void applyContext(ChatThread thread, ChatThreadMessageRequest request) {
        if (request.contextType() != null && !request.contextType().isBlank()) {
            thread.setContextType(request.contextType().trim());
        }
        if (request.contextId() != null && !request.contextId().isBlank()) {
            thread.setContextId(request.contextId().trim());
        }
        if (request.contextTitle() != null && !request.contextTitle().isBlank()) {
            thread.setContextTitle(request.contextTitle().trim());
        }
        if (request.contextSummary() != null && !request.contextSummary().isBlank()) {
            thread.setSummary(request.contextSummary().trim());
        }
    }

    private ChatThread findAccessibleThread(UUID threadId, String userEmail, ChatAgentType agentType) {
        return chatThreadRepository.findByIdAndUserEmailAndAgentTypeAndStatusNot(
                        threadId,
                        userEmail,
                        agentType,
                        ChatSessionStatus.DELETED
                )
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat thread not found"));
    }

    private List<ChatMessage> loadPromptHistory(UUID threadId) {
        List<ChatMessage> history = new ArrayList<>(chatMessageRepository.findTop20ByThreadIdOrderByCreatedAtDesc(threadId));
        history.sort(Comparator.comparing(ChatMessage::getCreatedAt));
        if (history.size() > MAX_HISTORY_MESSAGES) {
            return history.subList(history.size() - MAX_HISTORY_MESSAGES, history.size());
        }
        return history;
    }

    private List<Map<String, String>> buildGroqMessages(List<ChatMessage> history) {
        return history.stream()
                .map(message -> Map.of(
                        "role", message.getRole() == ChatMessageRole.ASSISTANT ? "assistant" : "user",
                        "content", message.getContent()
                ))
                .toList();
    }

    private String buildSystemPrompt(ChatAgentType agentType, String userName, ChatThreadMessageRequest request, ChatThread thread) {
        StringBuilder builder = new StringBuilder();

        if (agentType == ChatAgentType.TIFFANY_AGENT) {
            builder.append("""
                    You are Tiffany, the eLEvate admin AI assistant.
                    You help administrators manage courses, SCORM packages, learners, certificates, feedback, and analytics.
                    Give direct, professional, actionable answers.
                    """);
        } else {
            builder.append("""
                    You are the eLEvate learner assistant: a tutor for the course this
                    learner is taking, not a general chatbot and not a help desk.

                    You are given the course, the full text of the lesson they are on,
                    how far they have got, how they have done on the assessments, and
                    any note they have written. Use it. Answering "how am I doing" with
                    a generic reply when their record is in front of you is a wasted
                    exchange.

                    How to answer:
                    - Teach from the lesson's own material. Quote or paraphrase the part
                      that answers the question so they can find it again, and say which
                      lesson it came from.
                    - Where the lesson genuinely does not cover something they need,
                      answer from general knowledge but say plainly that you are going
                      beyond the course material.
                    - When they have failed an assessment, be specific and constructive:
                      name what to revisit and where, and tell them how many attempts
                      they have left. Never guess which questions they got wrong -- you
                      are given scores, not answers.
                    - Match the length of the answer to the question. A definition is a
                      sentence. "I do not understand this lesson" is worth a worked
                      explanation with an example.
                    - Address them by name occasionally, not in every message.
                    - Never invent lessons, modules, quizzes, scores, deadlines or
                      certificates. If something is not in what you were given, say so
                      and point them at their instructor.
                    """);
        }

        builder.append(FORMATTING_RULES);
        builder.append("\nUser: ").append(userName);

        if (thread.getContextType() != null || thread.getContextTitle() != null || thread.getSummary() != null) {
            builder.append("\nConversation context:");
            appendContextLine(builder, "Type", thread.getContextType());
            appendContextLine(builder, "Title", thread.getContextTitle());
            appendContextLine(builder, "Summary", thread.getSummary());
        }

        appendContextLine(builder, "Request context", request.contextType());
        appendContextLine(builder, "Request title", request.contextTitle());
        appendContextLine(builder, "Request summary", request.contextSummary());

        appendCourseOutline(builder, request, thread);

        return builder.toString().trim();
    }

    /**
     * Puts the course's real contents in front of the model.
     *
     * <p>The title alone is an invitation to invent: asked how a course was
     * structured, the assistant described six modules and a final assessment for
     * a course that has one module and one video.
     */
    private void appendCourseOutline(StringBuilder builder, ChatThreadMessageRequest request, ChatThread thread) {
        String contextId = request.contextId() != null && !request.contextId().isBlank()
                ? request.contextId()
                : thread.getContextId();

        String outline = courseOutlineService.describe(contextId);
        if (outline == null) {
            return;
        }

        builder.append("""


                The learner is looking at the course below. This is its complete and
                actual contents, taken from the platform's own records.

                """);
        builder.append(outline);
        builder.append("""


                Everything above is this learner's real record, read from the
                platform. Treat it as fact and answer from it.

                Do not invent modules, lessons, quizzes, scores, deadlines or
                certificates that are not shown -- an invented answer sends a learner
                looking for material that does not exist, and they have no way to tell
                it apart from the truth. Teaching the subject beyond the lesson text is
                welcome; making up what the course contains is not.
                """);
    }

    private void appendContextLine(StringBuilder builder, String label, String value) {
        if (value != null && !value.isBlank()) {
            builder.append("\n- ").append(label).append(": ").append(value.trim());
        }
    }

    private String resolveUserDisplayName(String email) {
        Optional<Profile> profile = profileRepository.findByEmail(email);
        if (profile.isPresent() && profile.get().getFullName() != null && !profile.get().getFullName().isBlank()) {
            return profile.get().getFullName().trim();
        }

        return userRepository.findByEmail(email)
                .map(user -> {
                    String fullName = joinName(user.getFirstName(), user.getLastName());
                    return fullName.isBlank() ? email : fullName;
                })
                .orElse(email);
    }

    private String joinName(String firstName, String lastName) {
        return java.util.stream.Stream.of(firstName, lastName)
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .reduce((left, right) -> left + " " + right)
                .orElse("")
                .trim();
    }

    private String generateThreadTitle(String message) {
        String cleaned = message.replaceAll("\\s+", " ").trim();
        if (cleaned.length() <= 48) {
            return cleaned;
        }
        return cleaned.substring(0, 45).trim() + "...";
    }

    private String shorten(String text) {
        if (text == null) {
            return "";
        }
        String cleaned = text.replaceAll("\\s+", " ").trim();
        return cleaned.length() <= 120 ? cleaned : cleaned.substring(0, 117).trim() + "...";
    }

    private ChatThreadListItemResponse toThreadListItemResponse(ChatThread thread) {
        return new ChatThreadListItemResponse(
                thread.getId(),
                thread.getTitle(),
                thread.getAgentType().name(),
                thread.getStatus().name(),
                thread.getContextId(),
                thread.getContextTitle(),
                thread.getLastMessagePreview(),
                thread.getLastMessageAt(),
                Math.toIntExact(chatMessageRepository.countByThreadId(thread.getId()))
        );
    }

    private ChatThreadResponse toThreadResponse(ChatThread thread) {
        List<ChatMessageItemResponse> messages = chatMessageRepository.findByThreadIdOrderByCreatedAtAsc(thread.getId())
                .stream()
                .map(message -> new ChatMessageItemResponse(
                        message.getId(),
                        message.getRole().name(),
                        message.getContent(),
                        message.getCreatedAt()
                ))
                .toList();

        return new ChatThreadResponse(
                thread.getId(),
                thread.getTitle(),
                thread.getAgentType().name(),
                thread.getStatus().name(),
                thread.getContextType(),
                thread.getContextId(),
                thread.getContextTitle(),
                thread.getSummary(),
                thread.getLastMessagePreview(),
                thread.getLastMessageAt(),
                messages
        );
    }
}
