package com.bitlab.internship.service.impl;

import com.bitlab.internship.dto.auth.*;
import com.bitlab.internship.mappers.AuthMapper;
import com.bitlab.internship.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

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
            log.debug("Sending token request to Keycloak URI: {}", tokenUri);
            Map<String, Object> response = restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formData)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});

            log.info("User {} authenticated successfully", request.getUsername());
            return authMapper.toTokenResponse(response);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.BadRequest ex) {
            log.error("Authentication failed for user: {}. Reason: {}", request.getUsername(), ex.getMessage());
            throw new BadCredentialsException("Invalid username or password");
        }
    }

    @Override
    public TokenResponseDto refreshToken(RefreshTokenRequestDto requestDto) {
       log.info("Refreshing access token using refresh token");

       MultiValueMap<String, String> formData=new LinkedMultiValueMap<>();
       formData.add("grant_type", "refresh_token");
       formData.add("client_id", clientId);
       formData.add("client_secret", clientSecret);
       formData.add("refresh_token", requestDto.getRefreshToken());

       try {
           log.debug("Sending refresh token request to Keycloak URI: {}", tokenUri);
            Map<String, Object> response= restClient.post()
                    .uri(tokenUri)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formData)
                    .retrieve()
                    .body(new ParameterizedTypeReference<>() {});
            log.info("access token refreshed successfully");
            return authMapper.toTokenResponse(response);
       }catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.BadRequest ex){
           log.error("Token refresh failed. Reason: {}", ex.getMessage());
            throw new BadCredentialsException("Invalid or expired refresh token");
       }
    }

    @Override
    public UserResponseDto registerUser(RegisterUserRequestDto request) {
        log.info("Registering new user '{}' with role '{}'", request.getUsername(), request.getRole());

        String adminToken = getServiceAccountToken();

        // 1. Создаём пользователя в Keycloak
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
            throw new IllegalStateException("Keycloak did not return Location header after user creation");
        }
        String path = location.getPath();
        String userId = path.substring(path.lastIndexOf('/') + 1);

        // 2. Получаем представление роли из Keycloak
        Map<String, Object> roleRepresentation = restClient.get()
                .uri(adminRolesUri + "/" + request.getRole())
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {});

        // 3. Назначаем роль созданному пользователю
        restClient.post()
                .uri(adminUsersUri + "/" + userId + "/role-mappings/realm")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(roleRepresentation))
                .retrieve()
                .toBodilessEntity();

        log.info("User '{}' registered successfully with ID: {}", request.getUsername(), userId);

        return UserResponseDto.builder()
                .id(userId)
                .username(request.getUsername())
                .email(request.getEmail())
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .role(request.getRole())
                .build();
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
                .body(new ParameterizedTypeReference<>() {});

        if (response == null || !response.containsKey("access_token")) {
            throw new IllegalStateException("Failed to obtain service account token from Keycloak");
        }
        return response.get("access_token").toString();
    }
}