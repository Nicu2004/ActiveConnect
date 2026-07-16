package org.example.backend.controller;

import org.example.backend.dto.GroupDtos.*;
import org.example.backend.model.GroupPermission;
import org.example.backend.service.GroupService;
import org.example.backend.model.Conversation;
import org.example.backend.model.User;
import org.example.backend.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.List;

@RestController
@RequestMapping("/api/auth/groups")
public class GroupController {

    private final GroupService groupService;
    private final UserRepository userRepository;
    public static final EnumSet<GroupPermission> EDITOR_PERMS = EnumSet.of(GroupPermission.DELETE_MESSAGES);

    public GroupController(GroupService groupService, UserRepository userRepository) {
        this.groupService = groupService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public GroupRef create(Authentication auth, @RequestBody CreateGroupRequest req) {
        Conversation g = groupService.createGroup(req.name(), currentUserId(auth), req.memberIds());
        return new GroupRef(g.getId(), g.getName());
    }

    @PostMapping("/{groupId}/apply")
    public void apply(Authentication auth, @PathVariable Long groupId) {
        groupService.apply(groupId, currentUserId(auth));
    }

    @GetMapping("/{groupId}/applicants")
    public List<ApplicantView> applicants(Authentication auth, @PathVariable Long groupId) {
        return groupService.listApplicants(groupId, currentUserId(auth)).stream()
                .map(m -> new ApplicantView(
                        m.getUserId(),
                        userRepository.findById(m.getUserId()).map(User::getName).orElse("Unknown")))
                .toList();
    }
    @GetMapping
    public List<GroupView> myGroups(Authentication auth) {
        return groupService.myGroups(currentUserId(auth));
    }

    @PostMapping("/{groupId}/applicants/{userId}/accept")
    public void accept(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.acceptApplicant(groupId, userId, currentUserId(auth));
    }

    @PostMapping("/{groupId}/applicants/{userId}/reject")
    public void reject(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.rejectApplicant(groupId, userId, currentUserId(auth));
    }

    private Long currentUserId(Authentication auth) {
        if (auth == null || auth instanceof AnonymousAuthenticationToken)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        String email = (auth.getPrincipal() instanceof OAuth2User o) ? o.getAttribute("email") : auth.getName();
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)).getId();
    }
    /** GET /api/auth/groups/{groupId}/members — toți participanții cu rol + status */
    @GetMapping("/{groupId}/members")
    public List<org.example.backend.views.GroupMemberView> members(Authentication auth, @PathVariable Long groupId) {
        return groupService.listMembers(groupId, currentUserId(auth));
    }

    /** DELETE /api/auth/groups/{groupId}/members/{userId} — scoate un membru activ (kick) */
    @DeleteMapping("/{groupId}/members/{userId}")
    public void kick(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.kickMember(groupId, userId, currentUserId(auth));
    }

    /** PUT /api/auth/groups/{groupId}/members/{userId}/role — body { "role": "EDITOR" } */
    @PutMapping("/{groupId}/members/{userId}/role")
    public void changeRole(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId,
                           @RequestBody RoleRequest req) {
        groupService.changeRole(groupId, userId, String.valueOf(req.role()), currentUserId(auth));
    }

    /** POST /api/auth/groups/{groupId}/members/{userId}/ban */
    @PostMapping("/{groupId}/members/{userId}/ban")
    public void ban(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.banMember(groupId, userId, currentUserId(auth));
    }

    /** DELETE /api/auth/groups/{groupId}/members/{userId}/ban — unban */
    @DeleteMapping("/{groupId}/members/{userId}/ban")
    public void unban(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.unbanMember(groupId, userId, currentUserId(auth));
    }

    /** POST /api/auth/groups/{groupId}/transfer/{userId} — îl faci pe target noul admin */
    @PostMapping("/{groupId}/transfer/{userId}")
    public void transfer(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.transferOwnership(groupId, userId, currentUserId(auth));
    }

    /** POST /api/auth/groups/{groupId}/leave */
    @PostMapping("/{groupId}/leave")
    public void leave(Authentication auth, @PathVariable Long groupId) {
        groupService.leaveGroup(groupId, currentUserId(auth));
    }
    @PostMapping("/{groupId}/members/{userId}/promote")
    public void promote(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.promoteToEditor(groupId, userId, currentUserId(auth));
    }

    @PostMapping("/{groupId}/members/{userId}/demote")
    public void demote(Authentication auth, @PathVariable Long groupId, @PathVariable Long userId) {
        groupService.demoteToMember(groupId, userId, currentUserId(auth));
    }
    @GetMapping("/search")
    public List<GroupSearchView> search(Authentication auth, @RequestParam String query) {
        return groupService.searchGroups(query, currentUserId(auth));
    }
}