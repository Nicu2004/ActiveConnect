package org.example.backend.views;

import org.example.backend.model.MembershipStatus;

public record GroupMemberView(
        Long userId,
        String name,
        boolean online,        // populează din User dacă ții presence, altfel rămâne false
        String role,        // MEMBER | EDITOR | ADMIN
        MembershipStatus status // ACTIVE | PENDING | BANNED
) {}