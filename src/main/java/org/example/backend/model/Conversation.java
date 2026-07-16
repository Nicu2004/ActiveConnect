package org.example.backend.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * A conversation is either a 1:1 direct chat (isGroup = false, exactly 2 members)
 * or a group (isGroup = true, N members). Both share this table and have a unique id.
 */
@Entity
@Table(name = "conversations")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor @Builder
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** true = group chat, false = 1:1 direct conversation */
    @Column(name = "is_group", nullable = false)
    private boolean isGroup;

    /** group name; null for direct conversations */
    private String name;

    /**
     * Ids of the users in this conversation (2 for a DM, N for a group).
     * Stored in a join table: conversation_members(conversation_id, user_id).
     */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "conversation_members",
            joinColumns = @JoinColumn(name = "conversation_id"))
    @Column(name = "user_id", nullable = false)
    @Builder.Default
    private Set<Long> memberIds = new HashSet<>();
    @Column(name = "category")
    private String category;
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "owner_id")
    private Long ownerId;
    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
    }
}