package org.example.backend.dto;

import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Getter
@Setter
public class RegistrationRequest {
    private String email;
    private String name;
    private String forename;
    private String password;
    private LocalDate birthDate;
}