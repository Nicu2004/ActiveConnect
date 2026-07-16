package org.example.backend.websocket;

import lombok.RequiredArgsConstructor;
import org.example.backend.security.JwtService; // <-- ADAPT: your JWT utility class
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Authenticates the STOMP CONNECT frame using the JWT in the
 * "Authorization: Bearer &lt;token&gt;" header, then attaches the user as the
 * session Principal so @MessageMapping methods can read principal.getName().
 *
 * This is the ONE place you wire your own JWT parsing. If you don't have a
 * JwtService, replace the extractUsername(...) call with an inline jjwt parse
 * using the same signing key your SecurityConfig uses to mint tokens. Simple Text Oriented Messaging Protocol
 */
@Component
@RequiredArgsConstructor
public class StompAuthChannelInterceptor implements ChannelInterceptor {

    private final JwtService jwtService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor =
                MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String header = accessor.getFirstNativeHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring(7);
                String email = jwtService.extractEmail(token); // validates + returns subject (email)
                var auth = new UsernamePasswordAuthenticationToken(email, null, List.of());
                accessor.setUser(auth); // becomes the Principal in @MessageMapping handlers
            }
        }
        return message;
    }
}