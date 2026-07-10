package com.scorm.elevate.repository.chatRepository;

import com.scorm.elevate.entity.chat.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    List<ChatMessage> findByThreadIdOrderByCreatedAtAsc(UUID threadId);

    List<ChatMessage> findTop20ByThreadIdOrderByCreatedAtDesc(UUID threadId);

    long countByThreadId(UUID threadId);
}
