package org.example.backend.repository;

import org.example.backend.model.SportEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SportEventRepository extends JpaRepository<SportEvent, Long> {
    List<SportEvent> findByConversationIdOrderByStartsAtAsc(Long conversationId);
}