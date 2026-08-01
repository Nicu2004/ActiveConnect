package org.example.backend.websocket;

import lombok.RequiredArgsConstructor;
import org.example.backend.websocket.StompAuthChannelInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.*;

import org.springframework.beans.factory.annotation.Value;





@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final StompAuthChannelInterceptor authInterceptor;
    @Value("${app.cors.allowed-origins}")
    private String[] allowedOrigins;
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(
                      allowedOrigins
                );
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // in-memory broker; destinations clients subscribe to
        registry.enableSimpleBroker("/topic", "/queue");
        // destinations clients publish to (the @MessageMapping prefix)
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        // authenticate the JWT once, at STOMP CONNECT
        registration.interceptors(authInterceptor);
    }
}