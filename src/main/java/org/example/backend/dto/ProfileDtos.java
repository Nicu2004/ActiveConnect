package org.example.backend.dto;

import java.util.List;
import java.util.Set;

public class ProfileDtos {
    public record ProfileView(String photoUrl, List<String> interests) {}
    public record InterestsRequest(Set<String> interests) {}
}