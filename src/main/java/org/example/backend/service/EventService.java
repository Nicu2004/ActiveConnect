package org.example.backend.service;

import org.example.backend.dto.EventDtos.*;
import org.example.backend.model.GroupRole;
import org.example.backend.model.SportEvent;
import org.example.backend.model.User;
import org.example.backend.repository.SportEventRepository;
import org.example.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class EventService {

    private final SportEventRepository eventRepo;
    private final UserRepository userRepository;
    private final GroupService groupService;

    public EventService(SportEventRepository eventRepo, UserRepository userRepository, GroupService groupService) {
        this.eventRepo = eventRepo;
        this.userRepository = userRepository;
        this.groupService = groupService;
    }

    @Transactional
    public List<EventView> listEvents(Long convId, Long requesterId) {
        groupService.assertActiveMember(convId, requesterId);
        List<EventView> out = new ArrayList<>();
        for (SportEvent e : eventRepo.findByConversationIdOrderByStartsAtAsc(convId))
            out.add(toView(e, requesterId, false));
        return out;
    }

    @Transactional
    public EventView getEvent(Long convId, Long eventId, Long requesterId) {
        groupService.assertActiveMember(convId, requesterId);
        return toView(requireEventInGroup(convId, eventId), requesterId, true);
    }

    @Transactional
    public EventView createEvent(Long convId, Long creatorId, EventRequest req) {
        groupService.assertActiveMember(convId, creatorId);

        SportEvent e = SportEvent.builder()
                .conversationId(convId).creatorId(creatorId)
                .title(req.title().trim()).sport(req.sport()).level(req.level())
                .locationName(req.locationName()).address(req.address())
                .latitude(req.latitude()).longitude(req.longitude())
                .startsAt(req.startsAt()).capacity(req.capacity())
                .build();
        return toView(eventRepo.save(e), creatorId, true);
    }

    @Transactional
    public EventView updateEvent(Long convId, Long eventId, Long editorId, EventRequest req) {
        SportEvent e = requireEventInGroup(convId, eventId);

        assertCanModifyEvent(convId, e, editorId);

        e.setTitle(req.title().trim());
        e.setSport(req.sport());
        e.setLevel(req.level());
        e.setLocationName(req.locationName());
        e.setAddress(req.address());
        e.setLatitude(req.latitude());
        e.setLongitude(req.longitude());
        e.setStartsAt(req.startsAt());
        e.setCapacity(req.capacity());
        return toView(eventRepo.save(e), editorId, true);
    }

    @Transactional
    public void deleteEvent(Long convId, Long eventId, Long requesterId) {
        SportEvent e = requireEventInGroup(convId, eventId);

        assertCanModifyEvent(convId, e, requesterId);

        eventRepo.delete(e);
    }

    @Transactional
    public EventView joinEvent(Long convId, Long eventId, Long userId) {
        groupService.assertActiveMember(convId, userId);
        SportEvent e = requireEventInGroup(convId, eventId);
        if (e.getCapacity() != null && !e.getParticipantIds().contains(userId)
                && e.getParticipantIds().size() >= e.getCapacity())
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Event is full");
        e.getParticipantIds().add(userId);
        return toView(eventRepo.save(e), userId, true);
    }

    @Transactional
    public EventView leaveEvent(Long convId, Long eventId, Long userId) {
        groupService.assertActiveMember(convId, userId);
        SportEvent e = requireEventInGroup(convId, eventId);
        e.getParticipantIds().remove(userId);
        return toView(eventRepo.save(e), userId, true);
    }

    private SportEvent requireEventInGroup(Long convId, Long eventId) {
        SportEvent e = eventRepo.findById(eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found"));
        if (!e.getConversationId().equals(convId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Event not in this group");
        return e;
    }

    private String nameOf(Long userId) {
        return userRepository.findById(userId).map(User::getName).orElse("Unknown");
    }

    private void assertCanModifyEvent(Long convId, SportEvent event, Long requesterId) {
        if (event.getCreatorId().equals(requesterId)) return;

        GroupRole requesterRole = groupService.getRole(convId, requesterId);

        if (requesterRole == GroupRole.OWNER) return;

        if (requesterRole == GroupRole.EDITOR) {
            GroupRole creatorRole = groupService.getRole(convId, event.getCreatorId());
            if (creatorRole == GroupRole.OWNER) return;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Nu ai permisiuni de editare.");
    }

    private EventView toView(SportEvent e, Long requesterId, boolean withParticipants) {
        List<Participant> people = null;
        if (withParticipants) {
            people = new ArrayList<>();
            for (Long uid : e.getParticipantIds()) people.add(new Participant(uid, nameOf(uid)));
        }

        GroupRole creatorRole = groupService.getRole(e.getConversationId(), e.getCreatorId());

        return new EventView(
                e.getId(), e.getConversationId(), e.getCreatorId(), nameOf(e.getCreatorId()),
                creatorRole,
                e.getTitle(), e.getSport(), e.getLevel(), e.getLocationName(), e.getAddress(),
                e.getLatitude(), e.getLongitude(), e.getStartsAt(), e.getCapacity(),
                e.getParticipantIds().size(), e.getParticipantIds().contains(requesterId), people);
    }

    public void assertGroupOwner(Long convId, Long userId) {
        if (groupService.getRole(convId, userId) != GroupRole.OWNER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the group owner can export the roster.");
        }
    }
}