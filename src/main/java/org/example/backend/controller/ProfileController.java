package org.example.backend.controller;

import org.example.backend.dto.ProfileDtos.*;
import org.example.backend.model.User;
import org.example.backend.model.UserProfile;
import org.example.backend.repository.UserProfileRepository;
import org.example.backend.repository.UserRepository;
import org.springframework.http.*;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

@RestController
@RequestMapping("/api/auth/profile")
public class ProfileController {

    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;

    public ProfileController(UserRepository userRepository, UserProfileRepository profileRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
    }

    // current user's extras (photo url + interests)
    @GetMapping("/me")
    public ProfileView myProfile(Authentication auth) {
        User user = currentUser(auth);
        UserProfile profile = profileRepository.findByUserId(user.getId()).orElse(null);
        return toView(user, profile);
    }

    // upload / replace the current user's photo
    @PostMapping("/photo")
    public ProfileView uploadPhoto(Authentication auth, @RequestParam("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Empty file");
        User user = currentUser(auth);
        UserProfile profile = profileRepository.findByUserId(user.getId())
                .orElseGet(() -> { UserProfile p = new UserProfile(); p.setUser(user); return p; });
        profile.setPhoto(file.getBytes());
        profile.setPhotoContentType(file.getContentType());
        profileRepository.save(profile);
        return toView(user, profile);
    }

    // serve a user's photo — PUBLIC so <img> works for everyone
    @GetMapping("/photo/{userId}")
    public ResponseEntity<byte[]> getPhoto(@PathVariable Long userId) {
        UserProfile profile = profileRepository.findByUserId(userId).orElse(null);
        if (profile == null || profile.getPhoto() == null) return ResponseEntity.notFound().build();
        MediaType type = profile.getPhotoContentType() != null
                ? MediaType.parseMediaType(profile.getPhotoContentType())
                : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type).body(profile.getPhoto());
    }

    // save sport interests
    @PutMapping("/interests")
    public ProfileView saveInterests(Authentication auth, @RequestBody InterestsRequest req) {
        User user = currentUser(auth);
        UserProfile profile = profileRepository.findByUserId(user.getId())
                .orElseGet(() -> { UserProfile p = new UserProfile(); p.setUser(user); return p; });
        profile.setInterests(req.interests() == null ? new HashSet<>() : new HashSet<>(req.interests()));
        profileRepository.save(profile);
        return toView(user, profile);
    }

    // ---- helpers ----
    private User currentUser(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        String email = (auth.getPrincipal() instanceof OAuth2User o) ? o.getAttribute("email") : auth.getName();
        if (email == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    private ProfileView toView(User user, UserProfile profile) {
        String photoUrl = (profile != null && profile.getPhoto() != null)
                ? "/api/auth/profile/photo/" + user.getId() : null;
        List<String> interests = (profile == null || profile.getInterests() == null)
                ? new ArrayList<>() : new ArrayList<>(profile.getInterests());
        return new ProfileView(photoUrl, interests);
    }
}