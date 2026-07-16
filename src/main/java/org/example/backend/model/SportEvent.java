package org.example.backend.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "sport_events", indexes = {
        @Index(name = "idx_event_conversation", columnList = "conversation_id, starts_at")
})
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class SportEvent {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "conversation_id", nullable = false)
    private Long conversationId;          // grupul căruia îi aparține

    @Column(nullable = false)
    private Long creatorId;

    @Column(nullable = false)
    private String title;

    private String sport;                 // Football, Tennis, Running...
    private String level;                 // Beginner / Intermediate / Advanced
    private String locationName;
    private String address;
    private Double latitude;
    private Double longitude;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    private Integer capacity;             // null = nelimitat

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "event_participants", joinColumns = @JoinColumn(name = "event_id"))
    @Column(name = "user_id")
    @Builder.Default
    private Set<Long> participantIds = new HashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (participantIds == null) participantIds = new HashSet<>();
    }
}