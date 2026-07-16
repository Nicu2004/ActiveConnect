package org.example.backend.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String forename;

    // @JsonIgnore ensures the password never accidentally gets sent to the React frontend!
    @JsonIgnore
    private String password;

    private String authProvider;

    private LocalDate birthDate;
    // Don't forget to generate your Getters and Setters for these two fields!
    @Column(columnDefinition = "TEXT")
    private String googleAccessToken;

    @Column(columnDefinition = "TEXT")
    private String googleRefreshToken;

    // --- CHAT APPLICATION RELATIONSHIPS ---

    // This is all you need! Hibernate creates the "user_friends" table automatically.
    // Lombok's @Getter handles creating getFriendIds() for you.
    @ElementCollection(fetch = FetchType.EAGER) // EAGER ensures the list is loaded when you fetch the user
    @CollectionTable(
            name = "user_friends",
            joinColumns = @JoinColumn(name = "user_id")
    )
    @Column(name = "friend_id")
    private Set<Long> friendIds = new HashSet<>();

    // Custom equals and hashCode based ONLY on the database ID
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User)) return false;
        return id != null && id.equals(((User) o).getId());
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }

}