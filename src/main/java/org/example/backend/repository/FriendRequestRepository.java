package org.example.backend.repository;

import org.example.backend.model.FriendRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FriendRequestRepository extends JpaRepository<FriendRequest, Long> {
    // Find requests sent TO me
    List<FriendRequest> findByReceiverIdAndStatus(Long receiverId, String status);

    // Find requests I sent TO others
    List<FriendRequest> findBySenderIdAndStatus(Long senderId, String status);

    // Find a specific request between two people
    Optional<FriendRequest> findBySenderIdAndReceiverId(Long senderId, Long receiverId);
}