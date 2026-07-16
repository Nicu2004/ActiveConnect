package org.example.backend.dto;

import java.time.Instant;

public record PostView(
        Long id,
        Long authorId,
        String authorName,
        String description,
        Double latitude,
        Double longitude,
        String placeName,
        int likeCount,
        boolean likedByMe,
        Instant createdAt
) {}