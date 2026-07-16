package org.example.backend.controller;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.example.backend.algorithm.CodeGenerator;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.example.backend.security.JwtService;
import org.example.backend.service.EmailServiceImpl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@AllArgsConstructor
@RestController
@RequestMapping("/api/auth")
public class EmailVerificationController {

    private final UserRepository userRepository;
    private final EmailServiceImpl emailService;
    private final JwtService jwtService;

    // registration codes, keyed by email
    private final Map<String, CodeEntry> codes = new ConcurrentHashMap<>();
    // pending email changes for logged-in users, keyed by user id
    private final Map<Long, Pending> pending = new ConcurrentHashMap<>();

    // ---------------- registration ----------------
    @PostMapping("/check-email")
    public ResponseEntity<?> checkEmail(@RequestBody Map<String, String> payload) {
        String raw = payload.get("email");
        if (raw == null || raw.isBlank())
            return ResponseEntity.badRequest().body(Map.of("error", "Email is required"));
        String email = raw.trim().toLowerCase();

        if (userRepository.findByEmail(email).isPresent())
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "Email is already taken."));

        String code = CodeGenerator.generateCode(6);
        codes.put(email, new CodeEntry(code, Instant.now().plus(10, ChronoUnit.MINUTES)));
        emailService.sendSimpleMessage(email, "Verification Code", code);
        return ResponseEntity.ok(Map.of("message", "Email available, code sent"));
    }

    @PostMapping("/verify-code")
    public ResponseEntity<?> verifyCode(@RequestBody CodeVerifier cv) {
        String email = cv.getEmail() == null ? "" : cv.getEmail().trim().toLowerCase();
        CodeEntry entry = codes.get(email);

        if (entry == null || entry.expiry().isBefore(Instant.now())) {
            codes.remove(email);
            return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).body(Map.of("status", "code expired or not found"));
        }
        if (!entry.code().equals(cv.getCode()))
            return ResponseEntity.status(HttpStatus.NOT_ACCEPTABLE).body(Map.of("status", "code is not correct"));

        codes.remove(email);
        return ResponseEntity.ok(Map.of("status", "ok"));
    }

    // ---------------- email change (logged-in) ----------------
    @PostMapping("/profile/email/request")
    public void requestChange(Authentication auth, @RequestBody EmailRequest req) {
        User user = currentUser(auth);

        if (user.getAuthProvider() != null && !user.getAuthProvider().isBlank()
                && !"LOCAL".equalsIgnoreCase(user.getAuthProvider()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email is managed by your sign-in provider");

        String newEmail = req.email() == null ? "" : req.email().trim().toLowerCase();
        if (newEmail.isBlank() || !newEmail.contains("@"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid email");
        if (newEmail.equalsIgnoreCase(user.getEmail()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That's already your email");
        if (userRepository.existsByEmail(newEmail))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");

        String code = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        pending.put(user.getId(), new Pending(newEmail, code, Instant.now().plus(10, ChronoUnit.MINUTES)));
        emailService.sendSimpleMessage(newEmail, "Verify your new email", code);
    }

    @PostMapping("/profile/email/confirm")
    public Map<String, String> confirmChange(Authentication auth, @RequestBody CodeRequest req) {
        User user = currentUser(auth);
        Pending p = pending.get(user.getId());

        boolean valid = p != null
                && p.expiry().isAfter(Instant.now())
                && p.code().equals(req.code() == null ? null : req.code().trim());
        if (!valid) {
            pending.remove(user.getId());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired code");
        }
        if (userRepository.existsByEmail(p.newEmail()))   // grabbed between request and confirm
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");

        user.setEmail(p.newEmail());
        userRepository.save(user);
        pending.remove(user.getId());

        // old token's subject was the old email → hand back a fresh one
        return Map.of("token", jwtService.generateToken(p.newEmail(), user.getName()));
    }

    // ---------------- helpers ----------------
    private User currentUser(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        String email = (auth.getPrincipal() instanceof OAuth2User o) ? o.getAttribute("email") : auth.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private record CodeEntry(String code, Instant expiry) {}
    private record Pending(String newEmail, String code, Instant expiry) {}
    public record EmailRequest(String email) {}
    public record CodeRequest(String code) {}
}

@AllArgsConstructor
@Getter
class CodeVerifier {
    String email;
    String code;
}