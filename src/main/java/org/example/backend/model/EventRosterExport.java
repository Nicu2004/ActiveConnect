package org.example.backend.model; // ← match your package

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "event_roster_exports")
public class EventRosterExport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long eventId;

    @Column(nullable = false)
    private Long generatedBy;

    @Column(nullable = false)
    private String fileName;

    @Column(nullable = false)
    private int participantCount;

    @Lob
    @Column(nullable = false, columnDefinition = "LONGBLOB")
    private byte[] data;

    @Column(nullable = false, updatable = false)
    private Instant generatedAt = Instant.now();

    protected EventRosterExport() {}

    public EventRosterExport(Long eventId, Long generatedBy, String fileName, int participantCount, byte[] data) {
        this.eventId = eventId;
        this.generatedBy = generatedBy;
        this.fileName = fileName;
        this.participantCount = participantCount;
        this.data = data;
    }

    public Long getId() { return id; }
    public Long getEventId() { return eventId; }
    public Long getGeneratedBy() { return generatedBy; }
    public String getFileName() { return fileName; }
    public int getParticipantCount() { return participantCount; }
    public byte[] getData() { return data; }
    public Instant getGeneratedAt() { return generatedAt; }
}