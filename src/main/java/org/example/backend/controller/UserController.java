package org.example.backend.controller;

import lombok.AllArgsConstructor;
import lombok.Getter;
import org.aspectj.apache.bcel.classfile.Code;
import org.aspectj.weaver.GeneratedReferenceTypeDelegate;
import org.example.backend.algorithm.CodeGenerator;
import org.example.backend.dto.LoginRequest;
import org.example.backend.dto.RegistrationRequest;
import org.example.backend.model.FriendRequest;
import org.example.backend.model.User;
import org.example.backend.repository.FriendRequestRepository;
import org.example.backend.repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.example.backend.security.JwtService;
import org.example.backend.service.EmailServiceImpl;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import org.springframework.security.oauth2.core.user.OAuth2User;


import javax.crypto.SecretKey;
import java.time.LocalDate;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

import static org.example.backend.validation.UserValidation.IsUserValid;

@AllArgsConstructor
@RestController
@RequestMapping("/api/auth")
//@CrossOrigin(origins = "http://localhost:5173")

public class UserController {

    @Autowired
    private final PasswordEncoder passwordEncoder;
    @Autowired
    private final UserRepository userRepository;
    @Autowired
    private final EmailServiceImpl emailService;
    @Autowired
    private final JwtService jwtService;
    @Autowired
    private FriendRequestRepository friendRequestRepository;

    public record BirthDateRequest(String birthDate) {}

    // Ensure this matches the exact key used in your filter!


    // 1. MANUAL REGISTER (Email/Password)
    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegistrationRequest req) {
        if (userRepository.findByEmail(req.getEmail()).isPresent()) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", "Email is already taken"));
        }

        User newUser = new User();
        newUser.setEmail(req.getEmail());
        newUser.setName(req.getName());
        newUser.setForename(req.getForename());
        newUser.setBirthDate(req.getBirthDate());
        // NOW it will work because RegistrationRequest doesn't have @JsonIgnore
        newUser.setPassword(passwordEncoder.encode(req.getPassword()));
        newUser.setAuthProvider("LOCAL");

        if (IsUserValid(newUser)) {
            userRepository.save(newUser);
            return ResponseEntity.ok(Map.of("message", "User registered successfully!"));
        }
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("status", "You must be at least 18 years old"));
    }

    // 2. MANUAL LOGIN (Email/Password)
    @PostMapping("/login")
    public ResponseEntity<?> loginUser(@RequestBody LoginRequest loginRequest) {


        System.out.println(loginRequest.getEmail());
        String email = loginRequest.getEmail();
        String password = loginRequest.getPassword();

        Optional<User> userOpt = userRepository.findByEmail(email);

        // Simple validation check (use BCrypt match check here in production)


        if (userOpt.isEmpty() || !passwordEncoder.matches(loginRequest.getPassword(), userOpt.get().getPassword())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Invalid credentials."));
        }

        // Issue JWT token if match is successful
        String jwt = jwtService.generateToken(email, userOpt.get().getName());

        // 5. Send back exactly what React expects: 'token' keys
        return ResponseEntity.ok(Map.of(
                "token", jwt,
                "user", userOpt.get().getName()
        ));
    }



    @GetMapping("/users/me")
    public ResponseEntity<?> getCurrentUser(Authentication authentication) {
        String email = (authentication.getPrincipal() instanceof OAuth2User o)
                ? o.getAttribute("email")
                : authentication.getName();          // JWT case: name == email

        return userRepository.findByEmail(email)
                .<ResponseEntity<?>>map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found in database."));
    }
    @GetMapping("/users/search")
    public ResponseEntity<?> searchUsers(@RequestParam String query) {
        System.out.println("Search is called");
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String currentEmail = authentication.getName();

        // We use a Set instead of a List to automatically prevent duplicates
        // (in case someone's name is "123" and their ID is also 123)
        Set<User> searchResults = new HashSet<>();

        // 1. First, check if the user typed a number. If they did, search by ID!
        try {
            Long searchId = Long.parseLong(query.trim());
            userRepository.findById(searchId).ifPresent(searchResults::add);
        } catch (NumberFormatException e) {
            // The query contains letters, so it's not an ID. We just ignore this step.
        }

        // 2. Then, search by Name (just like before)
        searchResults.addAll(userRepository.findByNameContainingIgnoreCase(query.trim()));

        // 3. Filter out the person doing the searching, and convert back to a List for React
        List<User> finalResults = searchResults.stream()
                .filter(user -> !user.getEmail().equals(currentEmail))
                .collect(Collectors.toList());

        return ResponseEntity.ok(finalResults);
    }
    @PostMapping("/friends/request/{receiverId}")
    public ResponseEntity<?> sendFriendRequest(@PathVariable Long receiverId) {
        String currentEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User sender = userRepository.findByEmail(currentEmail).orElseThrow();

        // Check if request already exists
        if (friendRequestRepository.findBySenderIdAndReceiverId(sender.getId(), receiverId).isPresent()) {
            return ResponseEntity.badRequest().body("Request already sent!");
        }

        FriendRequest request = new FriendRequest(sender.getId(), receiverId, "PENDING");
        friendRequestRepository.save(request);
        return ResponseEntity.ok("Request sent!");
    }

    // 2. GET INCOMING PENDING REQUESTS (Returns the User profiles of the senders!)
    @GetMapping("/friends/requests/incoming")
    public ResponseEntity<List<User>> getIncomingRequests() {
        String currentEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User me = userRepository.findByEmail(currentEmail).orElseThrow();

        // Find all pending requests where I am the receiver
        List<FriendRequest> requests = friendRequestRepository.findByReceiverIdAndStatus(me.getId(), "PENDING");

        // Convert those sender IDs into actual User profiles so React can show their names/avatars
        List<User> pendingUsers = requests.stream()
                .map(req -> userRepository.findById(req.getSenderId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toList());

        return ResponseEntity.ok(pendingUsers);
    }

    // 3. ACCEPT A REQUEST
    @PutMapping("/friends/accept/{senderId}")
    @Transactional
    public ResponseEntity<?> acceptRequest(@PathVariable Long senderId) {

        System.out.println("DEBUG: The /friends/accept/{senderId endpoint was called!");
        String currentEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User me = userRepository.findByEmail(currentEmail).orElseThrow();

        FriendRequest request = friendRequestRepository.findBySenderIdAndReceiverId(senderId, me.getId())
                .orElseThrow(() -> new RuntimeException("Request not found"));

        request.setStatus("ACCEPTED");
        friendRequestRepository.save(request);

        // Add each other to your actual friends lists
        me.getFriendIds().add(senderId);
        User sender = userRepository.findById(senderId).orElseThrow();
        sender.getFriendIds().add(me.getId());
        userRepository.save(me);
        userRepository.save(sender);

        return ResponseEntity.ok("Friend accepted!");
    }
    @DeleteMapping("/friends/request/{senderId}")
    public ResponseEntity<?> declineRequest(@PathVariable Long senderId) {
        System.out.println("DEBUG: The /friends/request/{senderId} endpoint was called!");
        String currentEmail = SecurityContextHolder.getContext().getAuthentication().getName();
        User me = userRepository.findByEmail(currentEmail).orElseThrow();

        // Find the pending request sent from them to you
        FriendRequest request = friendRequestRepository.findBySenderIdAndReceiverId(senderId, me.getId())
                .orElseThrow(() -> new RuntimeException("Request not found"));

        // Delete it completely
        friendRequestRepository.delete(request);

        return ResponseEntity.ok("Request declined and deleted.");
    }

    @GetMapping("/friends")
    @Transactional
    public ResponseEntity<?> getMyFriends() {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String currentEmail;

            // FIX: Smart Extraction
            // If Spring is using the OAuth2 Session Cookie from Google/Microsoft:
            if (authentication.getPrincipal() instanceof OAuth2User oauthUser) {
                currentEmail = oauthUser.getAttribute("email");
            }
            // If Spring is using your custom JWT:
            else {
                currentEmail = authentication.getName();
            }

            System.out.println("DEBUG EXTRACTED EMAIL: " + currentEmail);

            User me = userRepository.findByEmail(currentEmail)
                    .orElseThrow(() -> new RuntimeException("User not found for: " + currentEmail));

            if (me.getFriendIds() == null || me.getFriendIds().isEmpty()) {
                return ResponseEntity.ok(Collections.emptyList());
            }

            List<User> myFriends = userRepository.findAllById(me.getFriendIds());
            return ResponseEntity.ok(myFriends);

        } catch (Exception e) {
            System.err.println("CRASH IN /friends: " + e.getMessage());
            return ResponseEntity.internalServerError().body("Server error: " + e.getMessage());
        }
    }
    @PutMapping("/users/birthdate")
    public ResponseEntity<?> setBirthDate(@RequestBody BirthDateRequest request,
                                          Authentication authentication) {
        if (authentication == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }

        User user = userRepository.findByEmail(authentication.getName()).orElse(null);
        if (user == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("error", "User not found"));
        }

        // Locked once set — mirrors the frontend's birthDateLocked
        if (user.getBirthDate() != null) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Birth date already set"));
        }

        LocalDate birthDate;
        try {
            birthDate = LocalDate.parse(request.birthDate()); // <input type="date"> sends YYYY-MM-DD
        } catch (DateTimeParseException e) {
            return ResponseEntity.badRequest().body(Map.of("error", "Invalid date format"));
        }

        // Re-validate 18+ server-side — never trust the client
        if (Period.between(birthDate, LocalDate.now()).getYears() < 18) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "You must be at least 18 years old"));
        }

        user.setBirthDate(birthDate);
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("birthDate", birthDate.toString()));
    }
}