package org.example.backend.repository;

import org.example.backend.model.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    /** the existing 1:1 conversation between two users, if any */
    @Query("""
           select c from Conversation c
           where c.isGroup = false
             and :a member of c.memberIds
             and :b member of c.memberIds
           """)
    Optional<Conversation> findDirectBetween(@Param("a") Long a, @Param("b") Long b);

    /** all conversations (groups + DMs) a user belongs to, newest first */
    @Query("""
           select c from Conversation c
           where :userId member of c.memberIds
           order by c.createdAt desc
           """)
    List<Conversation> findAllForUser(@Param("userId") Long userId);
    @Query("select c from Conversation c where c.isGroup = true and lower(c.name) like lower(concat('%', :q, '%'))")
    List<Conversation> searchGroupsByName(@Param("q") String q);
}