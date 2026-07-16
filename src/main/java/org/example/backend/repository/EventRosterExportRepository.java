package org.example.backend.repository;

import org.example.backend.model.EventRosterExport;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EventRosterExportRepository extends JpaRepository<EventRosterExport, Long> {
    List<EventRosterExport> findByEventIdOrderByGeneratedAtDesc(Long eventId);
}