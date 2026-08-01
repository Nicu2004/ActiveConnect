package org.example.backend.controller;

import com.google.genai.Client;
import com.google.genai.types.Content;
import com.google.genai.types.GenerateContentConfig;
import com.google.genai.types.GenerateContentResponse;
import com.google.genai.types.Part;
import org.example.backend.model.User;
import org.example.backend.model.UserProfile;
import org.example.backend.repository.UserProfileRepository;
import org.example.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final Client genai;
    private final UserRepository userRepository;
    private final UserProfileRepository userProfileRepository;

    @Value("${google.genai.model:gemini-2.0-flash}")
    private String model;

    public AiController(UserRepository userRepository,
                        UserProfileRepository userProfileRepository,
                        @Value("${google.genai.api-key}") String apiKey) {
        // TEMP DEBUG: confirm the key is actually being loaded
        System.out.println("[AiController] Gemini key loaded, length=" + (apiKey == null ? "null" : apiKey.length()));
        this.genai = Client.builder()
                .apiKey(apiKey)
                .vertexAI(false)
                .build();
        this.userRepository = userRepository;
        this.userProfileRepository = userProfileRepository;
    }

    public record ChatMessage(String role, String content) {}
    public record ChatRequest(List<ChatMessage> messages) {}

    @PostMapping("/chat")
    public ResponseEntity<?> chat(@RequestBody ChatRequest request, Authentication authentication) {
        if (request.messages() == null || request.messages().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "No messages"));
        }
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User user = userRepository.findByEmail(authentication.getName()).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", "User not found"));
        }

        String name = user.getForename() != null ? user.getForename() : user.getName();

        Set<String> interests = userProfileRepository.findByUserId(user.getId())
                .map(UserProfile::getInterests)
                .orElseGet(Collections::emptySet);

        String interestsText = interests.isEmpty()
                ? "no sports selected yet"
                : String.join(", ", interests);

        String conversation = request.messages().stream()
                .map(m -> ("assistant".equals(m.role()) ? "Coach" : "User") + ": " + m.content())
                .collect(Collectors.joining("\n"));

        String prompt = """
            You are a friendly, practical fitness and sports training coach inside the ActiveConnect app.
            You are coaching %s. Their sports of interest are: %s.
            Tailor advice to these sports when relevant, and address them by name occasionally.
            Give concrete, safe, actionable advice. Keep responses concise and well-structured.
            When asked for a training session, include warm-up, main set, and cooldown.

            Conversation so far:
            %s

            Coach:""".formatted(name, interestsText, conversation);

        try {
            GenerateContentResponse response = genai.models.generateContent(
                    model,
                    prompt,
                    GenerateContentConfig.builder().temperature(0.4f).build());

            String reply = response.text();
            return ResponseEntity.ok(Map.of("reply", reply == null ? "" : reply));
        } catch (Exception e) {
            // TEMP DEBUG: print the real cause instead of swallowing it
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of("error", "AI request failed: " + e.getMessage()));
        }
    }
}