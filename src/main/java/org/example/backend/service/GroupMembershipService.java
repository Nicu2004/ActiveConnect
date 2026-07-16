package org.example.backend.service;

import org.example.backend.model.GroupRole;
import org.example.backend.views.GroupMemberView;
import org.springframework.context.annotation.Bean;

import java.util.List;

public interface GroupMembershipService {
    List<GroupMemberView> listMembers(Long groupId, Long callerId);
    void approve(Long groupId, Long targetUserId, Long callerId);
    void rejectRequest(Long groupId, Long targetUserId, Long callerId);
    void kick(Long groupId, Long targetUserId, Long callerId);
    void changeRole(Long groupId, Long targetUserId, GroupRole newRole, Long callerId);
    void ban(Long groupId, Long targetUserId, Long callerId);
    void unban(Long groupId, Long targetUserId, Long callerId);
    void transferOwnership(Long groupId, Long targetUserId, Long callerId);
    void leave(Long groupId, Long callerId);
    void kickMember(Long groupId, Long targetUserId, Long callerId);
    void banMember(Long groupId, Long targetUserId, Long callerId);
    void unbanMember(Long groupId, Long targetUserId, Long callerId);
    void leaveGroup(Long groupId, Long callerId);
}