package com.bitlab.internship.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class UpdateUserRequestDto {
    private String username;

    @Email(message = "Invalid email format")
    private String email;
    private String firstName;
    private String lastName;

    @Size(min = 4, message = "New password must be at least 4 characters")
    private String newPassword;

    private String role;
}
