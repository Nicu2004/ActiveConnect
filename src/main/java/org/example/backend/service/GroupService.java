package org.example.backend.service;

import org.example.backend.dto.GroupDtos;
import org.example.backend.model.*;
import org.example.backend.repository.ConversationRepository;
import org.example.backend.repository.GroupMembershipRepository;
import org.example.backend.repository.UserRepository;
import org.example.backend.views.GroupMemberView;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.example.backend.controller.GroupController.EDITOR_PERMS;

@Service
public class GroupService {

    private final GroupMembershipRepository membershipRepo;
    private final ConversationRepository conversationRepo;
    private final UserRepository userRepository;


    private final SimpMessagingTemplate messagingTemplate;

    public GroupService(GroupMembershipRepository membershipRepo,
                        ConversationRepository conversationRepo,
                        UserRepository userRepository,
                        SimpMessagingTemplate messagingTemplate) {
        this.membershipRepo = membershipRepo;
        this.conversationRepo = conversationRepo;
        this.userRepository = userRepository;
        this.messagingTemplate = messagingTemplate;
    }
// Adaugă în GroupService.java

    public GroupRole getRole(Long convId, Long userId) {
        return membershipRepo.findByConversationIdAndUserId(convId, userId)
                .map(GroupMembership::getRole)
                .orElse(null);
    }

    // Aceasta va fi folosită de EventService pentru a verifica dacă e Owner sau Editor
    public boolean hasPermission(Long convId, Long userId, GroupPermission perm) {
        return membershipRepo.findByConversationIdAndUserId(convId, userId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE)
                .map(m -> m.getRole() == GroupRole.OWNER || m.getPermissions().contains(perm))
                .orElse(false);
    }
    public void assertCanManageEvents(Long convId, Long userId) {
        GroupMembership m = requireActiveMember(convId, userId);
        // OWNER are totul, sau EDITOR care are permisiunea specifică
        if (m.getRole() != GroupRole.OWNER && !m.getPermissions().contains(GroupPermission.MANAGE_EVENTS)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Nu ai permisiuni de manager");
        }
    }
    public Conversation createGroup(String name, Long ownerId, Set<Long> initialMemberIds) {
        Conversation group = Conversation.builder()
                .isGroup(true)
                .name(name)
                .ownerId(ownerId)
                .memberIds(new HashSet<>())
                .build();
        group.getMemberIds().add(ownerId);
        if (initialMemberIds != null) group.getMemberIds().addAll(initialMemberIds);
        group = conversationRepo.save(group);

        membershipRepo.save(GroupMembership.builder()
                .conversationId(group.getId()).userId(ownerId)
                .role(GroupRole.OWNER).status(MembershipStatus.ACTIVE).build());

        if (initialMemberIds != null) {
            for (Long uid : initialMemberIds) {
                if (uid.equals(ownerId)) continue;
                membershipRepo.save(GroupMembership.builder()
                        .conversationId(group.getId()).userId(uid)
                        .role(GroupRole.MEMBER).status(MembershipStatus.ACTIVE).build());
            }
        }
        return group;
    }

    public void apply(Long convId, Long userId) {
        membershipRepo.findByConversationIdAndUserId(convId, userId).ifPresent(m -> {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    m.getStatus() == MembershipStatus.ACTIVE ? "Already a member" : "Application already pending");
        });
        membershipRepo.save(GroupMembership.builder()
                .conversationId(convId).userId(userId)
                .role(GroupRole.MEMBER).status(MembershipStatus.PENDING).build());
    }

    public List<GroupMembership> listApplicants(Long convId, Long requesterId) {
        requirePermission(convId, requesterId, GroupPermission.ACCEPT_APPLICANTS);
        return membershipRepo.findByConversationIdAndStatus(convId, MembershipStatus.PENDING);
    }

    public void acceptApplicant(Long convId, Long applicantId, Long requesterId) {
        requirePermission(convId, requesterId, GroupPermission.ACCEPT_APPLICANTS);
        GroupMembership m = pendingApplicant(convId, applicantId);
        m.setStatus(MembershipStatus.ACTIVE);
        membershipRepo.save(m);
        // bridge: add to the conversation's member set so the chat sees them
        conversationRepo.findById(convId).ifPresent(c -> {
            c.getMemberIds().add(applicantId);
            conversationRepo.save(c);
        });
    }

    public void rejectApplicant(Long convId, Long applicantId, Long requesterId) {
        requirePermission(convId, requesterId, GroupPermission.ACCEPT_APPLICANTS);
        membershipRepo.delete(pendingApplicant(convId, applicantId));
    }

    // ---- helpers (reused by the moderation actions next) ----
    private GroupMembership pendingApplicant(Long convId, Long applicantId) {
        GroupMembership m = membershipRepo.findByConversationIdAndUserId(convId, applicantId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No application"));
        if (m.getStatus() != MembershipStatus.PENDING)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not a pending applicant");
        return m;
    }

    private GroupMembership requireActiveMember(Long convId, Long userId) {
        GroupMembership m = membershipRepo.findByConversationIdAndUserId(convId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not a member"));
        if (m.getStatus() != MembershipStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not an active member");
        return m;
    }

    private void requirePermission(Long convId, Long userId, GroupPermission perm) {
        GroupMembership m = requireActiveMember(convId, userId);
        if (m.getRole() != GroupRole.OWNER && !m.getPermissions().contains(perm))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing permission: " + perm);
    }
    public Conversation createGroup(String name, Long ownerId, Set<Long> initialMemberIds, String category) {
        Conversation group = Conversation.builder()
                .isGroup(true)
                .name(name)
                .category(category)
                .ownerId(ownerId)
                .memberIds(new HashSet<>())
                .build();
        group.getMemberIds().add(ownerId);
        if (initialMemberIds != null) group.getMemberIds().addAll(initialMemberIds);
        group = conversationRepo.save(group);

        membershipRepo.save(GroupMembership.builder()
                .conversationId(group.getId()).userId(ownerId)
                .role(GroupRole.OWNER).status(MembershipStatus.ACTIVE).build());

        if (initialMemberIds != null) {
            for (Long uid : initialMemberIds) {
                if (uid.equals(ownerId)) continue;
                membershipRepo.save(GroupMembership.builder()
                        .conversationId(group.getId()).userId(uid)
                        .role(GroupRole.MEMBER).status(MembershipStatus.ACTIVE).build());
            }
        }
        return group;
    }

    // the user's groups, read from group_memberships (ACTIVE rows) — survives refresh
    public List<org.example.backend.dto.GroupDtos.GroupView> myGroups(Long userId) {
        List<org.example.backend.dto.GroupDtos.GroupView> result = new ArrayList<>();
        for (GroupMembership m : membershipRepo.findByUserIdAndStatus(userId, MembershipStatus.ACTIVE)) {
            conversationRepo.findById(m.getConversationId()).ifPresent(c ->
                    result.add(new org.example.backend.dto.GroupDtos.GroupView(
                            c.getId(), c.getName(), new ArrayList<>(c.getMemberIds()), c.getCategory())));
        }
        return result;
    }
    public List<GroupMemberView> listMembers(Long convId, Long requesterId) {
        requireActiveMember(convId, requesterId); // orice membru activ vede lista
        List<GroupMemberView> out = new ArrayList<>();
        for (GroupMembership m : membershipRepo.findByConversationId(convId)) {
            String name = userRepository.findById(m.getUserId()).map(User::getName).orElse("Unknown");
            out.add(new GroupMemberView(m.getUserId(), name, false, displayRole(m), m.getStatus()));
        }
        return out;
    }
    private String displayRole(GroupMembership m) {
        if (m.getRole() == GroupRole.OWNER) return "OWNER";
        return perms(m).contains(GroupPermission.DELETE_MESSAGES) ? "EDITOR" : "MEMBER";
    }

    /* ===== moderare (owner-only deocamdată) ===== */
    public void kickMember(Long convId, Long targetId, Long requesterId) {
        requireOwner(convId, requesterId);
        if (targetId.equals(requesterId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use leave to remove yourself");
        GroupMembership target = requireActiveMember(convId, targetId);
        if (target.getRole() == GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot remove the owner");
        membershipRepo.delete(target);
        removeFromConversation(convId, targetId);
        messagingTemplate.convertAndSend("/topic/user/" + targetId, new GroupDtos.MembershipEvent("BANNED", convId));
    }

    public void promoteToEditor(Long convId, Long targetId, Long requesterId) {
        requireOwner(convId, requesterId);
        GroupMembership target = requireActiveMember(convId, targetId);
        if (target.getRole() == GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Owner already has every permission");
        perms(target).addAll(EDITOR_PERMS);
        membershipRepo.save(target);
    }

    public void demoteToMember(Long convId, Long targetId, Long requesterId) {
        requireOwner(convId, requesterId);
        GroupMembership target = requireActiveMember(convId, targetId);
        if (target.getRole() == GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Transfer ownership instead");
        perms(target).removeAll(EDITOR_PERMS);
        membershipRepo.save(target);
    }

    public void banMember(Long convId, Long targetId, Long requesterId) {
        requireOwner(convId, requesterId);
        if (targetId.equals(requesterId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't ban yourself");
        GroupMembership target = membershipRepo.findByConversationIdAndUserId(convId, targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not in this group"));
        if (target.getRole() == GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot ban the owner");
        target.setStatus(MembershipStatus.BANNED);
        perms(target).clear();
        membershipRepo.save(target);
        removeFromConversation(convId, targetId);
    }

    public void unbanMember(Long convId, Long targetId, Long requesterId) {
        requireOwner(convId, requesterId);
        GroupMembership target = membershipRepo.findByConversationIdAndUserId(convId, targetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No record"));
        if (target.getStatus() != MembershipStatus.BANNED)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not banned");
        membershipRepo.delete(target); // după unban poate aplica din nou
    }

    public void transferOwnership(Long convId, Long targetId, Long requesterId) {
        GroupMembership owner = requireOwner(convId, requesterId);
        if (targetId.equals(requesterId))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You're already the owner");
        GroupMembership target = requireActiveMember(convId, targetId);
        target.setRole(GroupRole.OWNER);
        membershipRepo.save(target);
        owner.setRole(GroupRole.MEMBER);
        perms(owner).clear();
        membershipRepo.save(owner);
        conversationRepo.findById(convId).ifPresent(c -> { c.setOwnerId(targetId); conversationRepo.save(c); });
    }

    public void leaveGroup(Long convId, Long requesterId) {
        GroupMembership me = requireActiveMember(convId, requesterId);
        if (me.getRole() == GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transfer ownership before leaving");
        membershipRepo.delete(me);
        removeFromConversation(convId, requesterId);
    }

    /* ===== helpers ===== */
    private GroupMembership requireOwner(Long convId, Long userId) {
        GroupMembership m = requireActiveMember(convId, userId);
        if (m.getRole() != GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Owner only");
        return m;
    }

    private Set<GroupPermission> perms(GroupMembership m) {
        if (m.getPermissions() == null) m.setPermissions(new HashSet<>());
        return m.getPermissions();
    }

    private void removeFromConversation(Long convId, Long userId) {

    }

    public void changeRole(Long convId, Long targetId, String role, Long requesterId) {
        requireOwner(convId, requesterId);
        GroupMembership target = requireActiveMember(convId, targetId);
        if (target.getRole() == GroupRole.OWNER)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Can't change the owner here");
        switch (role == null ? "" : role.toUpperCase()) {
            case "EDITOR" -> perms(target).addAll(EDITOR_PERMS);
            case "MEMBER" -> perms(target).removeAll(EDITOR_PERMS);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown role: " + role);
        }
        membershipRepo.save(target);
    }
    /** Delete: mereu mesajul propriu; altfel ai nevoie de DELETE_MESSAGES (OWNER le are pe toate). */
    public boolean canDeleteMessage(Long convId, Long authorId, Long requesterId) {
        if (requesterId.equals(authorId)) return true;
        return membershipRepo.findByConversationIdAndUserId(convId, requesterId)
                .filter(m -> m.getStatus() == MembershipStatus.ACTIVE)
                .map(m -> m.getRole() == GroupRole.OWNER
                        || (m.getPermissions() != null && m.getPermissions().contains(GroupPermission.DELETE_MESSAGES)))
                .orElse(false);
    }
    public List<GroupDtos.GroupSearchView> searchGroups(String query, Long userId) {
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return new ArrayList<>();
        List<GroupDtos.GroupSearchView> out = new ArrayList<>();
        for (Conversation c : conversationRepo.searchGroupsByName(q)) {
            var existing = membershipRepo.findByConversationIdAndUserId(c.getId(), userId);
            if (existing.isPresent()) {
                MembershipStatus st = existing.get().getStatus();
                if (st == MembershipStatus.ACTIVE || st == MembershipStatus.BANNED) continue; // deja membru, sau banat
            }
            String status = existing.map(m -> m.getStatus() == MembershipStatus.PENDING ? "PENDING" : "NONE").orElse("NONE");
            int count = c.getMemberIds() == null ? 0 : c.getMemberIds().size();
            out.add(new GroupDtos.GroupSearchView(c.getId(), c.getName(), c.getCategory(), count, status));
        }
        return out;
    }
    public void assertActiveMember(Long convId, Long userId) {
        requireActiveMember(convId, userId);
    }

}