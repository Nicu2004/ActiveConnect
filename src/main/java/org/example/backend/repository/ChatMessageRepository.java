package org.example.backend.repository;

import org.example.backend.model.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** full history, oldest first */
    List<ChatMessage> findByConversationIdOrderBySentAtAsc(Long conversationId);

    /** newest-first page — use this later to lazy-load older messages on scroll */
    List<ChatMessage> findByConversationIdOrderBySentAtDesc(Long conversationId, Pageable pageable);
}