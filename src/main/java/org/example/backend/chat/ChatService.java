package org.example.backend.chat;

import lombok.RequiredArgsConstructor;
import org.example.backend.model.ChatMessage;
import org.example.backend.model.Conversation;
import org.example.backend.model.MessageType;
import org.example.backend.model.User;
import org.example.backend.repository.ChatMessageRepository;
import org.example.backend.repository.ConversationRepository;
import org.example.backend.repository.UserRepository;   // your existing repo (needs findByEmail)
import org.example.backend.service.GroupService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ConversationRepository conversations;
    private final ChatMessageRepository messages;
    private final UserRepository users;

    /* ---------------- conversations ---------------- */
    private final GroupService groupService; // + în constructor

    @Transactional
    public ChatDtos.MessageEvent deleteMessage(Long requesterId, Long conversationId, Long messageId) {
        ChatMessage m = messages.findById(messageId)   // <- numele repo-ului tău de mesaje
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
        if (!m.getConversation().getId().equals(conversationId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message not in this conversation");
        if (!groupService.canDeleteMessage(conversationId, m.getSenderId(), requesterId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to delete this message");
        messages.delete(m);
        return new ChatDtos.MessageEvent("DELETED", messageId, null);
    }

    @Transactional
    public ChatDtos.MessageEvent editMessage(Long requesterId, Long conversationId, Long messageId, String content) {
        String text = content == null ? "" : content.trim();
        if (text.isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empty message");
        ChatMessage m = messages.findById(messageId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Message not found"));
        if (!m.getConversation().getId().equals(conversationId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message not in this conversation");
        if (!m.getSenderId().equals(requesterId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can only edit your own messages");
        if (m.getType() != MessageType.TEXT)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only text messages can be edited");
        m.setContent(text);
        messages.save(m);
        return new ChatDtos.MessageEvent("EDITED", messageId, text);
    }
    @Transactional
    public Conversation getOrCreateDirect(Long me, Long other) {
        if (Objects.equals(me, other))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot start a conversation with yourself");
        return conversations.findDirectBetween(me, other).orElseGet(() ->
                conversations.save(Conversation.builder()
                        .isGroup(false)
                        .memberIds(new HashSet<>(Set.of(me, other)))
                        .build()));
    }

    @Transactional
    public Conversation createGroup(String name, Set<Long> memberIds, Long creator) {
        Set<Long> all = new HashSet<>(memberIds == null ? Set.of() : memberIds);
        all.add(creator); // the creator is always a member
        return conversations.save(Conversation.builder()
                .isGroup(true)
                .name(name)
                .memberIds(all)
                .build());
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ConversationView> listForUser(Long userId) {
        return conversations.findAllForUser(userId).stream().map(this::view).toList();
    }

    /* ---------------- messages ---------------- */

    @Transactional(readOnly = true)
    public List<ChatDtos.MessageView> history(Long conversationId, Long requesterId) {
        requireMember(conversationId, requesterId);
        List<ChatMessage> msgs = messages.findByConversationIdOrderBySentAtAsc(conversationId);
        Map<Long, String> names = nameMap(
                msgs.stream().map(ChatMessage::getSenderId).collect(Collectors.toSet()));
        return msgs.stream()
                .map(m -> toView(m, conversationId, names.get(m.getSenderId())))
                .toList();
    }

    /** persist an incoming message and return the view to broadcast */
    @Transactional
    public ChatDtos.MessageView save(Long senderId, ChatDtos.SendMessageRequest req) {
        Conversation c = requireMember(req.conversationId(), senderId);
        ChatMessage saved = messages.save(ChatMessage.builder()
                .conversation(c)
                .senderId(senderId)
                .type(req.type() == null ? MessageType.TEXT : req.type())
                .content(req.content())
                .attachmentUrl(req.attachmentUrl())
                .attachmentName(req.attachmentName())
                .durationSeconds(req.durationSeconds())
                .build());
        return toView(saved, c.getId(), displayName(senderId));
    }

    /* ---------------- helpers ---------------- */

    /** loads the conversation and verifies the user is allowed to read/write it */
    private Conversation requireMember(Long conversationId, Long userId) {
        Conversation c = conversations.findById(conversationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation not found"));
        if (!c.getMemberIds().contains(userId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member of this conversation");
        return c;
    }

    private Map<Long, String> nameMap(Set<Long> ids) {
        Map<Long, String> map = new HashMap<>();
        users.findAllById(ids).forEach(u -> map.put(u.getId(), display(u)));
        return map;
    }

    private String displayName(Long userId) {
        return users.findById(userId).map(this::display).orElse("Unknown");
    }

    private String display(User u) {
        return u.getName(); // adjust to e.g. u.getName() + " " + u.getForename() if you prefer
    }

    public ChatDtos.ConversationView view(Conversation c) {
        return new ChatDtos.ConversationView(c.getId(), c.isGroup(), c.getName(), c.getMemberIds(), c.getCreatedAt());
    }

    private ChatDtos.MessageView toView(ChatMessage m, Long conversationId, String senderName) {
        return new ChatDtos.MessageView(m.getId(), conversationId, m.getSenderId(), senderName,
                m.getType(), m.getContent(), m.getAttachmentUrl(), m.getAttachmentName(),
                m.getDurationSeconds(), m.getSentAt());
    }
}