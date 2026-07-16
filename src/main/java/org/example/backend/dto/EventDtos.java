package org.example.backend.dto;

import jakarta.validation.constraints.*;
import org.jetbrains.annotations.NotNull;

import java.time.Instant;
import java.util.List;

public class EventDtos {

    public record EventRequest(
            @NotBlank String title,
            @NotBlank String sport,
            String level,
            String locationName,
            String address,
            Double latitude,
            Double longitude,
            @NotNull @Future Instant startsAt,
            @Positive Integer capacity
    ) {}

    public record EventView(
            Long id, Long conversationId, Long creatorId, String creatorName,
            org.example.backend.model.GroupRole creatorRole, String title, String sport, String level,
            String locationName, String address, Double latitude, Double longitude,
            Instant startsAt, Integer capacity,
            int participantCount, boolean joined, List<Participant> participants
    ) {}

    public record Participant(Long userId, String name) {}
}