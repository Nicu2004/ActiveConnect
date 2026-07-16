package org.example.backend.chat;

import org.example.backend.model.MessageType;

import java.time.Instant;
import java.util.Set;

/** Wire-format records, so we never expose JPA entities over the socket/REST. */
public final class ChatDtos {
    private ChatDtos() {}

    /** client -> server (WS). The sender is taken from the authenticated principal, NOT from here. */
    public record SendMessageRequest(
            Long conversationId,
            MessageType type,            // null -> TEXT
            String content,
            String attachmentUrl,
            String attachmentName,
            Integer durationSeconds
    ) {}
    public record DeleteRequest(Long id) {}
    public record EditRequest(Long id, String content) {}
    public record MessageEvent(String event, Long id, String content) {}
    /** client -> server (REST) to create a group */
    public record CreateGroupRequest(String name, Set<Long> memberIds) {}

    /** server -> clients (broadcast + history) */
    public record MessageView(
            Long id,
            Long conversationId,
            Long senderId,
            String senderName,
            MessageType type,
            String content,
            String attachmentUrl,
            String attachmentName,
            Integer durationSeconds,
            Instant sentAt
    ) {}

    public record ConversationView(
            Long id,
            boolean isGroup,
            String name,
            Set<Long> memberIds,
            Instant createdAt
    ) {}
}