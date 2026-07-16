package org.example.backend.chat;

import lombok.RequiredArgsConstructor;

import org.example.backend.chat.ChatDtos.*;
import org.example.backend.model.Conversation;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/chat")
@RequiredArgsConstructor
public class ChatController {

    private final ChatService chat;
    private final UserRepository userRepository;

    /* REST: history for a conversation (oldest -> newest, membership enforced) */
    @GetMapping("/history/{conversationId}")
    @Transactional
    public ResponseEntity<?> getHistory(@PathVariable Long conversationId) {
        try {
            // 1. Smart Extraction (Handles both Localhost JWT and Ngrok Cookie)
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String currentEmail;

            if (authentication.getPrincipal() instanceof OAuth2User oauthUser) {
                currentEmail = oauthUser.getAttribute("email");
            } else {
                currentEmail = authentication.getName();
            }

            // 2. Fetch the actual user from the DB to get their Long ID safely
            User me = userRepository.findByEmail(currentEmail)
                    .orElseThrow(() -> new RuntimeException("User not found for: " + currentEmail));

            // 3. Pass the guaranteed ID into your chat service
            List<ChatDtos.MessageView> history = chat.history(conversationId, me.getId());

            return ResponseEntity.ok(history);

        } catch (Exception e) {
            System.err.println("CRASH IN /chat/history: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }

    /* REST: get (or lazily create) the 1:1 conversation id with a friend */
    @GetMapping("/get-id/{friendId}")
    public ResponseEntity<?> getConversationId(@PathVariable Long friendId) {
        try {
            // 1. Smart Extraction (Handles both JWT and Cookies)
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String currentEmail;

            if (authentication.getPrincipal() instanceof OAuth2User oauthUser) {
                currentEmail = oauthUser.getAttribute("email");
            } else {
                currentEmail = authentication.getName();
            }

            // 2. Fetch the actual user from the database to get their true Long ID
            User me = userRepository.findByEmail(currentEmail)
                    .orElseThrow(() -> new RuntimeException("User not found for: " + currentEmail));

            // 3. Pass the guaranteed database IDs to your chat service
            Conversation conv = chat.getOrCreateDirect(me.getId(), friendId);

            return ResponseEntity.ok(conv.getId());

        } catch (Exception e) {
            System.err.println("CRASH IN /chat/get-id: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.internalServerError().build();
        }
    }

    /* WS: client publishes to /app/chat.send/{conversationId}; broadcast to subscribers */
    @MessageMapping("/chat.send/{conversationId}")
    @SendTo("/topic/chat/{conversationId}")
    public MessageView send(@DestinationVariable Long conversationId,
                            @Payload ChatDtos.SendMessageRequest body,
                            Principal principal) {


        System.out.println("SENDING A MESSAGE Is BEING CALLED");
        try {
            // 1. Smart Extraction directly from the STOMP Principal
            String currentEmail = principal.getName(); // Defaults to JWT name

            if (principal instanceof OAuth2AuthenticationToken oauthToken) {
                // If it's the Ngrok Session Cookie, grab the email attribute
                currentEmail = oauthToken.getPrincipal().getAttribute("email");
            }

            // 2. Fetch the real database User safely
            String finalCurrentEmail = currentEmail;
            User me = userRepository.findByEmail(currentEmail)
                    .orElseThrow(() -> new RuntimeException("STOMP user not found: " + finalCurrentEmail));

            // 3. Map the payload
            SendMessageRequest req = new SendMessageRequest(
                    conversationId, body.type(), body.content(),
                    body.attachmentUrl(), body.attachmentName(), body.durationSeconds());

            // 4. Save and return (broadcasting to the /topic automatically)
            return chat.save(me.getId(), req);

        } catch (Exception e) {
            // Trap the error so it doesn't crash the STOMP broker silently
            System.err.println("CRASH IN WS /chat.send: " + e.getMessage());
            e.printStackTrace();

            // Throwing an exception prevents @SendTo from broadcasting empty/null data
            throw new RuntimeException("Failed to process message", e);
        }
    }

    /* principal name = email, set by StompAuthChannelInterceptor (WS) and your JWT filter (REST) */
    private Long currentUserId(Principal principal) {
        return userRepository.findByEmail(principal.getName()).orElseThrow().getId();
    }
    /* WS: șterge un mesaj (al tău, sau owner/editor în grup) */
    @MessageMapping("/chat.delete/{conversationId}")
    @SendTo("/topic/chat/{conversationId}")
    public MessageEvent delete(@DestinationVariable Long conversationId,
                               @Payload DeleteRequest body,
                               Principal principal) {
        try {
            return chat.deleteMessage(stompUserId(principal), conversationId, body.id());
        } catch (Exception e) {
            System.err.println("CRASH IN WS /chat.delete: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("Failed to delete message", e);
        }
    }

    /* WS: editează un mesaj (doar mesajul tău, doar text) */
    @MessageMapping("/chat.edit/{conversationId}")
    @SendTo("/topic/chat/{conversationId}")
    public ChatDtos.MessageEvent edit(@DestinationVariable Long conversationId,
                                      @Payload ChatDtos.EditRequest body,
                                      Principal principal) {
        try {
            return chat.editMessage(stompUserId(principal), conversationId, body.id(), body.content());
        } catch (Exception e) {
            System.err.println("CRASH IN WS /chat.edit: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("Failed to edit message", e);
        }
    }

    /* extragere user din principalul STOMP (JWT name sau email din sesiunea OAuth2) */
    private Long stompUserId(Principal principal) {
        String email = principal.getName();
        if (principal instanceof OAuth2AuthenticationToken oauthToken) {
            email = oauthToken.getPrincipal().getAttribute("email");
        }
        String finalEmail = email;
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("STOMP user not found: " + finalEmail))
                .getId();
    }
}