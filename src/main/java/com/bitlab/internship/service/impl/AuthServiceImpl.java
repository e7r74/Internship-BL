package com.bitlab.internship.service.impl;

import com.bitlab.internship.dto.auth.*;
import com.bitlab.internship.mappers.AuthMapper;
import com.bitlab.internship.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private static final Set<String> MANAGED_ROLES =
            Set.of("USER", "ADMIN", "ROLE_USER", "ROLE_ADMIN");

    private final AuthMapper authMapper;
    private final RestClient restClient = RestClient.create();

    @Value("${keycloak.token-uri}")
    private String tokenUri;

    @Value("${keycloak.resource-client}")
    private String clientId;

    @Value("${keycloak.client-secret}")
    private String clientSecret;

    @Value("${keycloak.admin-users-uri}")
    private String adminUsersUri;

    @Value("${keycloak.admin-roles-uri}")
    private String adminRolesUri;

    @Override
    public TokenResponseDto login(LoginRequestDto request) {
        log.info("Authenticating user with username: {}", request.getUsername());

        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "password");
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("username", request.getUsername());
        formData.add("password", request.getPassword());

        try {
            Map<String, Object> response = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formData)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response == null) {
                throw new IllegalStateException("Keycloak returned an empty token response");
            }

            log.info("User {} authenticated successfully", request.getUsername());
            return authMapper.toTokenResponse(response);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.BadRequest ex) {
            log.error("Authentication failed for user: {}. Reason: {}",
                    request.getUsername(), ex.getMessage());
            throw new BadCredentialsException("Invalid username or password");
        }
    }

    @Override
    public TokenResponseDto refreshToken(RefreshTokenRequestDto requestDto) {
        log.info("Refreshing access token using refresh token");

        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "refresh_token");
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);
        formData.add("refresh_token", requestDto.getRefreshToken());

        try {
            Map<String, Object> response = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formData)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response == null) {
                throw new IllegalStateException("Keycloak returned an empty token response");
            }

            log.info("Access token refreshed successfully");
            return authMapper.toTokenResponse(response);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.BadRequest ex) {
            log.error("Token refresh failed. Reason: {}", ex.getMessage());
            throw new BadCredentialsException("Invalid or expired refresh token");
        }
    }

    @Override
    public UserResponseDto registerUser(RegisterUserRequestDto request) {
        log.info("Registering new user '{}' with role '{}'",
                request.getUsername(), request.getRole());

        String adminToken = getServiceAccountToken();

        Map<String, Object> userPayload = Map.of(
                "username", request.getUsername(),
                "email", request.getEmail(),
                "firstName", request.getFirstName(),
                "lastName", request.getLastName(),
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of(
                        "type", "password",
                        "value", request.getPassword(),
                        "temporary", false
                ))
        );

        ResponseEntity<Void> createResponse = restClient.post()
                .uri(adminUsersUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(userPayload)
                .retrieve()
                .toBodilessEntity();

        URI location = createResponse.getHeaders().getLocation();
        if (location == null) {
            throw new IllegalStateException(
                    "Keycloak did not return Location header after user creation");
        }

        String path = location.getPath();
        String userId = path.substring(path.lastIndexOf('/') + 1);

        try {
            URI roleUri = UriComponentsBuilder.fromUriString(adminRolesUri)
                    .pathSegment(request.getRole())
                    .build()
                    .toUri();

            Map<String, Object> roleRepresentation = restClient.get()
                    .uri(roleUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .body(new ParameterizedTypeReference<Map<String, Object>>() {});

            if (roleRepresentation == null) {
                throw new IllegalStateException(
                        "Keycloak returned an empty role representation");
            }

            URI userRolesUri = UriComponentsBuilder.fromUriString(adminUsersUri)
                    .pathSegment(userId, "role-mappings", "realm")
                    .build()
                    .toUri();

            restClient.post()
                    .uri(userRolesUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(roleRepresentation))
                    .retrieve()
                    .toBodilessEntity();

        } catch (Exception ex) {
            log.error("Failed to assign role '{}' to user '{}'. Rolling back user creation...",
                    request.getRole(), userId, ex);
            deleteKeycloakUser(userId, adminToken);
            throw ex;
        }

        log.info("User '{}' registered successfully with ID: {}",
                request.getUsername(), userId);

        return UserResponseDto.builder()
                .id(userId)
                .username(request.getUsername())
                .email(request.getEmail())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .role(request.getRole())
                .build();
    }

    @Override
    public UserResponseDto updateUser(
            String currentUsername,
            boolean isAdmin,
            UpdateUserRequestDto request
    ) {
        if (request.getRole() != null && !request.getRole().isBlank() && !isAdmin) {
            log.warn("Non-admin user '{}' attempted to change role to '{}'",
                    currentUsername, request.getRole());
            throw new AccessDeniedException("Only admins can assign or change roles");
        }

        String targetUsername = (isAdmin
                && request.getUsername() != null
                && !request.getUsername().isBlank())
                ? request.getUsername()
                : currentUsername;

        if (!isAdmin
                && request.getUsername() != null
                && !request.getUsername().isBlank()
                && !request.getUsername().equals(currentUsername)) {
            throw new AccessDeniedException("You can only update your own profile");
        }

        log.info("Updating user profile for '{}'", targetUsername);
        String adminToken = getServiceAccountToken();

        URI searchUserUri = UriComponentsBuilder.fromUriString(adminUsersUri)
                .queryParam("username", targetUsername)
                .queryParam("exact", true)
                .build()
                .toUri();

        List<Map<String, Object>> users = restClient.get()
                .uri(searchUserUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {});

        if (users == null || users.isEmpty()) {
            throw new IllegalArgumentException(
                    "User not found in Keycloak: " + targetUsername);
        }

        Map<String, Object> existingUser = users.get(0);

        Object idValue = existingUser.get("id");
        if (idValue == null) {
            throw new IllegalStateException(
                    "Keycloak user response does not contain an ID");
        }
        String userId = idValue.toString();

        String updatedEmail = request.getEmail() != null
                ? request.getEmail()
                : (String) existingUser.get("email");

        String updatedFirstName = request.getFirstName() != null
                ? request.getFirstName()
                : (String) existingUser.get("firstName");

        String updatedLastName = request.getLastName() != null
                ? request.getLastName()
                : (String) existingUser.get("lastName");

        Map<String, Object> updatePayload = new HashMap<>();
        updatePayload.put("username", targetUsername);
        updatePayload.put("email", updatedEmail);
        updatePayload.put("firstName", updatedFirstName);
        updatePayload.put("lastName", updatedLastName);
        updatePayload.put("enabled", true);

        URI userUri = UriComponentsBuilder.fromUriString(adminUsersUri)
                .pathSegment(userId)
                .build()
                .toUri();

        restClient.put()
                .uri(userUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(updatePayload)
                .retrieve()
                .toBodilessEntity();

        if (request.getNewPassword() != null && !request.getNewPassword().isBlank()) {
            log.info("Resetting password for user '{}'", targetUsername);

            Map<String, Object> passwordPayload = Map.of(
                    "type", "password",
                    "value", request.getNewPassword(),
                    "temporary", false
            );

            URI resetPasswordUri = UriComponentsBuilder.fromUriString(adminUsersUri)
                    .pathSegment(userId, "reset-password")
                    .build()
                    .toUri();

            restClient.put()
                    .uri(resetPasswordUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(passwordPayload)
                    .retrieve()
                    .toBodilessEntity();
        }

        String assignedRole = null;
        if (isAdmin && request.getRole() != null && !request.getRole().isBlank()) {
            replaceUserRole(userId, request.getRole(), adminToken);
            assignedRole = request.getRole();
        }

        return UserResponseDto.builder()
                .id(userId)
                .username(targetUsername)
                .email(updatedEmail)
                .firstName(updatedFirstName)
                .lastName(updatedLastName)
                .role(assignedRole)
                .build();
    }

    private void replaceUserRole(String userId, String newRoleName, String adminToken) {
        log.info("Replacing role for user '{}' with '{}'", userId, newRoleName);

        URI userRolesUri = UriComponentsBuilder.fromUriString(adminUsersUri)
                .pathSegment(userId, "role-mappings", "realm")
                .build()
                .toUri();

        List<Map<String, Object>> currentRoles = restClient.get()
                .uri(userRolesUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .body(new ParameterizedTypeReference<List<Map<String, Object>>>() {});

        if (currentRoles != null && !currentRoles.isEmpty()) {
            List<Map<String, Object>> rolesToRemove = currentRoles.stream()
                    .filter(role -> role.get("name") != null
                            && MANAGED_ROLES.contains(
                            role.get("name").toString().toUpperCase()))
                    .toList();

            if (!rolesToRemove.isEmpty()) {
                restClient.method(HttpMethod.DELETE)
                        .uri(userRolesUri)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(rolesToRemove)
                        .retrieve()
                        .toBodilessEntity();
            }
        }

        URI newRoleUri = UriComponentsBuilder.fromUriString(adminRolesUri)
                .pathSegment(newRoleName)
                .build()
                .toUri();

        Map<String, Object> roleRepresentation = restClient.get()
                .uri(newRoleUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});

        if (roleRepresentation == null) {
            throw new IllegalArgumentException(
                    "Role not found in Keycloak: " + newRoleName);
        }

        restClient.post()
                .uri(userRolesUri)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(roleRepresentation))
                .retrieve()
                .toBodilessEntity();
    }

    private void deleteKeycloakUser(String userId, String adminToken) {
        try {
            URI deleteUserUri = UriComponentsBuilder.fromUriString(adminUsersUri)
                    .pathSegment(userId)
                    .build()
                    .toUri();

            restClient.delete()
                    .uri(deleteUserUri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                    .retrieve()
                    .toBodilessEntity();

            log.info("Rolled back Keycloak user with ID: {}", userId);
        } catch (Exception cleanupEx) {
            log.error("Failed to rollback Keycloak user '{}': {}",
                    userId, cleanupEx.getMessage());
        }
    }

    private String getServiceAccountToken() {
        MultiValueMap<String, String> formData = new LinkedMultiValueMap<>();
        formData.add("grant_type", "client_credentials");
        formData.add("client_id", clientId);
        formData.add("client_secret", clientSecret);

        Map<String, Object> response = restClient.post()
                .uri(tokenUri)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(formData)
                .retrieve()
                .body(new ParameterizedTypeReference<Map<String, Object>>() {});

        if (response == null || !response.containsKey("access_token")) {
            throw new IllegalStateException(
                    "Failed to obtain service account token from Keycloak");
        }

        return response.get("access_token").toString();
    }
}
