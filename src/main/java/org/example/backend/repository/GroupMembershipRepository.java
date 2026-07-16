package org.example.backend.repository;

import org.example.backend.model.GroupMembership;
import org.example.backend.model.MembershipStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface GroupMembershipRepository extends JpaRepository<GroupMembership, Long> {
    Optional<GroupMembership> findByConversationIdAndUserId(Long conversationId, Long userId);
    List<GroupMembership> findByConversationIdAndStatus(Long conversationId, MembershipStatus status);
    List<GroupMembership> findByUserIdAndStatus(Long userId, MembershipStatus status);
    List<GroupMembership> findByConversationId(Long conversationId);
}