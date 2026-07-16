package org.example.backend.dto;

import org.example.backend.model.GroupRole;
import org.example.backend.model.MembershipStatus;

import java.util.Set;

public class GroupDtos {
    public record CreateGroupRequest(String name, Set<Long> memberIds, String category) {}
    public record GroupRef(Long id, String name) {}
    public record ApplicantView(Long userId, String name) {}
    public record GroupView(Long id, String name, java.util.List<Long> memberIds, String category) {}
    public record RoleRequest(String role) {}
    public record GroupMemberView(Long userId, String name, boolean online, String role, MembershipStatus status) {}
    public record MembershipEvent(String event, Long conversationId) {}
    public record GroupSearchView(Long id, String name, String category, int memberCount, String status) {}
}