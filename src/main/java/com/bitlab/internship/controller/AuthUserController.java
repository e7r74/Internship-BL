package com.bitlab.internship.controller;

import com.bitlab.internship.dto.auth.*;
import com.bitlab.internship.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.User;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth")
@Tag(name = "Auth User", description = "The current user taken from the Keycloak token")
public class AuthUserController {
    private final AuthService authService;
    public record CurrentUserResponse(String username, List<String> authorities) {}

    @GetMapping("/me")
    @Operation(summary = "Get the current user and its authorities (GrantedAuthority)")
    public ResponseEntity<CurrentUserResponse>  me(@AuthenticationPrincipal User user) {
        List<String> authorities = user.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .sorted()
                .toList();
        return ResponseEntity.ok(new CurrentUserResponse(user.getUsername(), authorities)) ;
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user via Keycloak and return JWT and Refresh tokens")
    public ResponseEntity<TokenResponseDto> login(@Valid @RequestBody LoginRequestDto requestDto){
       TokenResponseDto tokenResponseDto= authService.login(requestDto);
       return ResponseEntity.ok(tokenResponseDto);
    }

    @PostMapping("/refresh")
    @Operation(summary = "Refresh JWT token", description = "Issues a new JWT access token and refresh token using a valid refresh token")
    public ResponseEntity<TokenResponseDto> refreshToken (@Valid @RequestBody RefreshTokenRequestDto requestDto){
        TokenResponseDto tokenResponseDto= authService.refreshToken(requestDto);
        return ResponseEntity.ok(tokenResponseDto);
    }
    @PostMapping("/register")
    @Operation(summary = "Register a new user (Admin only)",
            description = "Creates a new user in Keycloak and assigns the specified role. Accessible only by ROLE_ADMIN.")
    public ResponseEntity<UserResponseDto> registerUser(@Valid @RequestBody RegisterUserRequestDto requestDto) {
        UserResponseDto createdUser = authService.registerUser(requestDto);
        return ResponseEntity.status(HttpStatus.CREATED).body(createdUser);
    }
    @PutMapping("update")
    @Operation(summary = "Update user profile and password",
            description = "Allows authenticated users to update their profile and password. Only admins can change roles.")
    public ResponseEntity<UserResponseDto> updateUser(@AuthenticationPrincipal User currentUser,
                                                      @Valid @RequestBody UpdateUserRequestDto requestDto){
        boolean isAdmin = currentUser.getAuthorities().stream()
                .anyMatch(auth -> auth.getAuthority().equals("ROLE_ADMIN"));
        UserResponseDto updatedUser = authService.updateUser(currentUser.getUsername(), isAdmin, requestDto);
        return ResponseEntity.ok(updatedUser);
    }

}