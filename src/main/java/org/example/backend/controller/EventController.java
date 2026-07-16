package org.example.backend.controller;

import jakarta.validation.Valid;
import org.example.backend.dto.EventDtos.*;
import org.example.backend.model.EventRosterExport;
import org.example.backend.repository.EventRosterExportRepository;
import org.example.backend.repository.UserRepository;
import org.example.backend.service.EventService;
import org.example.backend.service.RosterPdfService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/auth/groups/{groupId}/events")
public class EventController {

    private final EventService events;
    private final UserRepository userRepository;
    private final RosterPdfService rosterPdfService;
    private final EventRosterExportRepository rosterRepo;

    public EventController(EventService events,
                           UserRepository userRepository,
                           RosterPdfService rosterPdfService,
                           EventRosterExportRepository rosterRepo) {
        this.events = events;
        this.userRepository = userRepository;
        this.rosterPdfService = rosterPdfService;
        this.rosterRepo = rosterRepo;
    }

    @GetMapping
    public List<EventView> list(Authentication auth, @PathVariable Long groupId) {
        return events.listEvents(groupId, currentUserId(auth));
    }

    @GetMapping("/{eventId}")
    public EventView get(Authentication auth, @PathVariable Long groupId, @PathVariable Long eventId) {
        return events.getEvent(groupId, eventId, currentUserId(auth));
    }

    @PostMapping
    public EventView create(Authentication auth, @PathVariable Long groupId, @Valid @RequestBody EventRequest req) {
        return events.createEvent(groupId, currentUserId(auth), req);
    }

    @PutMapping("/{eventId}")
    public EventView update(Authentication auth, @PathVariable Long groupId, @PathVariable Long eventId,
                            @Valid @RequestBody EventRequest req) {
        return events.updateEvent(groupId, eventId, currentUserId(auth), req);
    }

    @DeleteMapping("/{eventId}")
    public void delete(Authentication auth, @PathVariable Long groupId, @PathVariable Long eventId) {
        events.deleteEvent(groupId, eventId, currentUserId(auth));
    }

    @PostMapping("/{eventId}/join")
    public EventView join(Authentication auth, @PathVariable Long groupId, @PathVariable Long eventId) {
        return events.joinEvent(groupId, eventId, currentUserId(auth));
    }

    @PostMapping("/{eventId}/leave")
    public EventView leave(Authentication auth, @PathVariable Long groupId, @PathVariable Long eventId) {
        return events.leaveEvent(groupId, eventId, currentUserId(auth));
    }

    @PostMapping("/{eventId}/roster-pdf")
    public ResponseEntity<byte[]> exportRoster(Authentication auth,
                                               @PathVariable Long groupId,
                                               @PathVariable Long eventId) {
        Long meId = currentUserId(auth);

        // Owner-only — see assertGroupOwner below (add to EventService)
        events.assertGroupOwner(groupId, meId);

        // Reuse the same view your list/get endpoints return (participants populated)
        EventView ev = events.getEvent(groupId, eventId, meId);

        byte[] pdf = rosterPdfService.build(ev);

        String safe = ev.title().replaceAll("[^\\w]+", "_").replaceAll("^_+|_+$", "");
        if (safe.isBlank()) safe = "event";
        String fileName = safe + "_roster.pdf";

        int count = ev.participants() != null ? ev.participants().size() : 0;
        rosterRepo.save(new EventRosterExport(eventId, meId, fileName, count, pdf));

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fileName + "\"")
                .body(pdf);
    }

    private Long currentUserId(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        String email = (auth.getPrincipal() instanceof OAuth2User o) ? o.getAttribute("email") : auth.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }
}