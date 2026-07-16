package org.example.backend.controller;

import org.example.backend.dto.PostView;
import org.example.backend.model.Post;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.example.backend.repository.PostRepository;
// import your User entity and UserRepository

import java.util.List;

@RestController
@RequestMapping("/api/auth/posts")
public class PostController {

    private final PostRepository postRepo;
    private final UserRepository userRepo;

    public PostController(PostRepository postRepo, UserRepository userRepo) {
        this.postRepo = postRepo;
        this.userRepo = userRepo;
    }

    // ──────────────────────────────────────────────────────────────
    // Adjust this to match how your other controllers resolve the user.
    // ──────────────────────────────────────────────────────────────
    private User currentUser(Authentication auth) {
        return userRepo.findByEmail(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
    }

    @GetMapping
    public List<PostView> feed(Authentication auth) {
        Long meId = currentUser(auth).getId();
        return postRepo.findFeed().stream()
                .map(p -> toView(p, meId))
                .toList();
    }

    @PostMapping
    public PostView create(@RequestBody CreatePostRequest req, Authentication auth) {
        User me = currentUser(auth);

        if (req.description() == null || req.description().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Description is required");
        }

        Post post = new Post();
        post.setAuthor(me);
        post.setDescription(req.description().trim());
        post.setLatitude(req.latitude());
        post.setLongitude(req.longitude());
        post.setPlaceName(req.placeName());

        return toView(postRepo.save(post), me.getId());
    }

    @PostMapping("/{id}/like")
    public PostView toggleLike(@PathVariable Long id, Authentication auth) {
        Long meId = currentUser(auth).getId();
        Post post = postRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        if (!post.getLikedBy().remove(meId)) {
            post.getLikedBy().add(meId);
        }
        return toView(postRepo.save(post), meId);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, Authentication auth) {
        Long meId = currentUser(auth).getId();
        Post post = postRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Post not found"));

        if (!post.getAuthor().getId().equals(meId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your post");
        }
        postRepo.delete(post);
        return ResponseEntity.noContent().build();
    }

    private PostView toView(Post p, Long meId) {
        return new PostView(
                p.getId(),
                p.getAuthor().getId(),
                p.getAuthor().getName(),
                p.getDescription(),
                p.getLatitude(),
                p.getLongitude(),
                p.getPlaceName(),
                p.getLikedBy().size(),
                p.getLikedBy().contains(meId),
                p.getCreatedAt()
        );
    }

    public record CreatePostRequest(
            String description,
            Double latitude,
            Double longitude,
            String placeName
    ) {}
}