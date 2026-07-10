package com.scorm.elevate.repository.chatRepository;

import com.scorm.elevate.entity.chat.ChatThread;
import com.scorm.elevate.enums.ChatAgentType;
import com.scorm.elevate.enums.ChatSessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ChatThreadRepository extends JpaRepository<ChatThread, UUID> {

    List<ChatThread> findByUserEmailAndAgentTypeAndStatusNotOrderByLastMessageAtDesc(
            String userEmail,
            ChatAgentType agentType,
            ChatSessionStatus status
    );

    Optional<ChatThread> findByIdAndUserEmailAndAgentTypeAndStatusNot(
            UUID id,
            String userEmail,
            ChatAgentType agentType,
            ChatSessionStatus status
    );

    long countByUserEmailAndAgentTypeAndStatusNot(String userEmail, ChatAgentType agentType, ChatSessionStatus status);
}
