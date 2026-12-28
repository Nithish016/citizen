package com.groundtruth.dto;

import com.groundtruth.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDtos {

    private AuthDtos() {}

    public record RegisterRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 100)
            String fullName,

            @NotBlank(message = "Email is required")
            @Email(message = "Valid email address is required")
            String email,

            String phone,
            String cityId,
            String preferredLanguage,
            Boolean privacyConsent,

            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
            @Pattern(
                    regexp = "^(?=.*[A-Za-z])(?=.*\\d).{8,100}$",
                    message = "Password must include at least one letter and one number"
            )
            String password
    ) {}

    public record LoginRequest(
            @NotBlank(message = "Email is required")
            @Email
            String email,

            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record UserProfileDto(
            String id,
            String fullName,
            String email,
            String phone,
            Role role,
            String cityId,
            String preferredLanguage
    ) {}

    public record AuthResponse(
            String token,
            UserProfileDto user
    ) {}
}
