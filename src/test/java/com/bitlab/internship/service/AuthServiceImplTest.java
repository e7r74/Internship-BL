package com.bitlab.internship.service;

import com.bitlab.internship.dto.auth.*;
import com.bitlab.internship.mappers.AuthMapper;
import com.bitlab.internship.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class AuthServiceImplTest {

    private AuthServiceImpl authService;
    private MockRestServiceServer mockServer;

    private final String tokenUri = "http://localhost:8081/realms/internship-realm/protocol/openid-connect/token";

    @BeforeEach
    void setUp() {
        AuthMapper authMapper = Mappers.getMapper(AuthMapper.class);
        authService = new AuthServiceImpl(authMapper);

        RestClient.Builder builder = RestClient.builder();
        mockServer = MockRestServiceServer.bindTo(builder).build();

        ReflectionTestUtils.setField(authService, "restClient", builder.build());
        ReflectionTestUtils.setField(authService, "tokenUri", tokenUri);
        ReflectionTestUtils.setField(authService, "clientId", "internship-client");
        ReflectionTestUtils.setField(authService, "clientSecret", "test-secret");
        ReflectionTestUtils.setField(authService, "adminUsersUri", "http://localhost:8081/admin/realms/internship-realm/users");
        ReflectionTestUtils.setField(authService, "adminRolesUri", "http://localhost:8081/admin/realms/internship-realm/roles");
    }

    @Test
    void login_Success_ReturnsTokens() {
        LoginRequestDto request = new LoginRequestDto();
        request.setUsername("admin_user");
        request.setPassword("12345");

        String keycloakJsonResponse = """
                {
                  "access_token": "mock-jwt-access-token",
                  "refresh_token": "mock-refresh-token",
                  "expires_in": 300,
                  "refresh_expires_in": 604800,
                  "token_type": "Bearer"
                }
                """;

        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andRespond(withSuccess(keycloakJsonResponse, MediaType.APPLICATION_JSON));

        TokenResponseDto response = authService.login(request);

        assertNotNull(response);
        assertEquals("mock-jwt-access-token", response.getAccessToken());
        assertEquals("mock-refresh-token", response.getRefreshToken());
        assertEquals(300L, response.getExpiresIn());
        assertEquals(604800L, response.getRefreshExpiresIn());
        assertEquals("Bearer", response.getTokenType());
        mockServer.verify();
    }

    @Test
    void login_InvalidCredentials_ThrowsBadCredentialsException() {
        LoginRequestDto request = new LoginRequestDto();
        request.setUsername("admin_user");
        request.setPassword("wrong_password");

        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        BadCredentialsException exception = assertThrows(
                BadCredentialsException.class,
                () -> authService.login(request)
        );

        assertEquals("Invalid username or password", exception.getMessage());
        mockServer.verify();
    }

    @Test
    void refreshToken_Success_ReturnsNewTokens() {
        RefreshTokenRequestDto request = new RefreshTokenRequestDto("valid-refresh-token");

        String keycloakJsonResponse = """
                {
                  "access_token": "new-mock-jwt-access-token",
                  "refresh_token": "new-mock-refresh-token",
                  "expires_in": 300,
                  "refresh_expires_in": 36000,
                  "token_type": "Bearer"
                }
                """;

        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andRespond(withSuccess(keycloakJsonResponse, MediaType.APPLICATION_JSON));

        TokenResponseDto response = authService.refreshToken(request);

        assertNotNull(response);
        assertEquals("new-mock-jwt-access-token", response.getAccessToken());
        assertEquals("new-mock-refresh-token", response.getRefreshToken());
        assertEquals(300L, response.getExpiresIn());
        mockServer.verify();
    }
    @Test
    void refreshToken_InvalidOrExpiredToken_ThrowsBadCredentialsException() {
        RefreshTokenRequestDto requestDto= new RefreshTokenRequestDto();

        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST));
        BadCredentialsException exception=assertThrows(
                BadCredentialsException.class,
                ()-> authService.refreshToken(requestDto)
        );

        assertEquals("Invalid or expired refresh token", exception.getMessage());
        mockServer.verify();
    }

    @Test
    void registerUser_Success_ReturnsCreatedUserResponse() {
        RegisterUserRequestDto request = new RegisterUserRequestDto(
                "new_intern",
                "intern@bitlab.kz",
                "Ali",
                "Khan",
                "pass1234",
                "ROLE_USER"
        );

        String adminUsersUri = "http://localhost:8081/admin/realms/internship-realm/users";
        String adminRolesUri = "http://localhost:8081/admin/realms/internship-realm/roles";
        String createdUserId = "11111111-2222-3333-4444-555555555555";

        // 1. Ожидаем запрос сервисного токена (client_credentials)
        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\": \"service-admin-token\"}", MediaType.APPLICATION_JSON));

        // 2. Ожидаем создание пользователя и возвращаем заголовок Location с ID
        mockServer.expect(requestTo(adminUsersUri))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withCreatedEntity(java.net.URI.create(adminUsersUri + "/" + createdUserId)));

        // 3. Ожидаем получение объекта роли ROLE_USER
        mockServer.expect(requestTo(adminRolesUri + "/ROLE_USER"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withSuccess("{\"id\": \"role-id-1\", \"name\": \"ROLE_USER\"}", MediaType.APPLICATION_JSON));

        // 4. Ожидаем назначение роли пользователю
        mockServer.expect(requestTo(adminUsersUri + "/" + createdUserId + "/role-mappings/realm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withNoContent());

        UserResponseDto result = authService.registerUser(request);

        assertNotNull(result);
        assertEquals(createdUserId, result.getId());
        assertEquals("new_intern", result.getUsername());
        assertEquals("intern@bitlab.kz", result.getEmail());
        assertEquals("ROLE_USER", result.getRole());
        mockServer.verify();
    }
    @Test
    void updateUser_NonAdminTriesToChangeRole_ThrowsAccessDeniedException() {
        UpdateUserRequestDto request = new UpdateUserRequestDto();
        request.setRole("ROLE_ADMIN");

        assertThrows(
                org.springframework.security.access.AccessDeniedException.class,
                () -> authService.updateUser("regular_user", false, request)
        );
    }

    @Test
    void updateUser_ValidProfileAndPasswordUpdate_ReturnsUpdatedUser() {
        UpdateUserRequestDto request = new UpdateUserRequestDto();
        request.setEmail("updated@bitlab.kz");
        request.setFirstName("UpdatedName");
        request.setLastName("UpdatedLast");
        request.setNewPassword("newPass123");

        String adminUsersUri = "http://localhost:8081/admin/realms/internship-realm/users";
        String userId = "user-uuid-123";

        // 1. Получение сервисного токена
        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\": \"service-admin-token\"}", MediaType.APPLICATION_JSON));

        // 2. Поиск пользователя по username
        mockServer.expect(requestTo(adminUsersUri + "?username=regular_user&exact=true"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withSuccess("[{\"id\": \"user-uuid-123\", \"email\": \"old@bitlab.kz\"}]", MediaType.APPLICATION_JSON));

        // 3. Обновление данных профиля (PUT)
        mockServer.expect(requestTo(adminUsersUri + "/" + userId))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withNoContent());

        // 4. Сброс пароля (PUT /reset-password)
        mockServer.expect(requestTo(adminUsersUri + "/" + userId + "/reset-password"))
                .andExpect(method(HttpMethod.PUT))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withNoContent());

        UserResponseDto result = authService.updateUser("regular_user", false, request);

        assertNotNull(result);
        assertEquals(userId, result.getId());
        assertEquals("regular_user", result.getUsername());
        assertEquals("updated@bitlab.kz", result.getEmail());
        assertEquals("UpdatedName", result.getFirstName());
        mockServer.verify();
    }

    @Test
    void registerUser_RoleAssignmentFails_RollsBackUserCreation() {
        RegisterUserRequestDto request = new RegisterUserRequestDto(
                "broken_intern",
                "broken@bitlab.kz",
                "Ali",
                "Khan",
                "pass1234",
                "INVALID_ROLE"
        );

        String adminUsersUri = "http://localhost:8081/admin/realms/internship-realm/users";
        String adminRolesUri = "http://localhost:8081/admin/realms/internship-realm/roles";
        String createdUserId = "99999999-2222-3333-4444-555555555555";

        // 1. Получение сервисного токена
        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\": \"service-admin-token\"}", MediaType.APPLICATION_JSON));

        // 2. Успешное создание пользователя
        mockServer.expect(requestTo(adminUsersUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withCreatedEntity(java.net.URI.create(adminUsersUri + "/" + createdUserId)));

        // 3. Ошибка при поиске роли (404 Not Found)
        mockServer.expect(requestTo(adminRolesUri + "/INVALID_ROLE"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        // 4. Ожидаем автоматический откат (DELETE созданного пользователя)
        mockServer.expect(requestTo(adminUsersUri + "/" + createdUserId))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withNoContent());

        assertThrows(Exception.class, () -> authService.registerUser(request));
        mockServer.verify();
    }

    @Test
    void updateUser_AdminChangesRole_RemovesOldRoleAndAssignsNewRole() {
        UpdateUserRequestDto request = new UpdateUserRequestDto();
        request.setUsername("intern_user");
        request.setRole("ROLE_ADMIN");

        String adminUsersUri = "http://localhost:8081/admin/realms/internship-realm/users";
        String adminRolesUri = "http://localhost:8081/admin/realms/internship-realm/roles";
        String userId = "user-uuid-456";

        // 1. Получение сервисного токена
        mockServer.expect(requestTo(tokenUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"access_token\": \"service-admin-token\"}", MediaType.APPLICATION_JSON));

        // 2. Поиск целевого пользователя
        mockServer.expect(requestTo(adminUsersUri + "?username=intern_user&exact=true"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"id\": \"user-uuid-456\", \"email\": \"intern@bitlab.kz\"}]", MediaType.APPLICATION_JSON));

        // 3. Обновление профиля (PUT)
        mockServer.expect(requestTo(adminUsersUri + "/" + userId))
                .andExpect(method(HttpMethod.PUT))
                .andRespond(withNoContent());

        // 4. Получение текущих ролей пользователя
        mockServer.expect(requestTo(adminUsersUri + "/" + userId + "/role-mappings/realm"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("[{\"id\": \"role-user-id\", \"name\": \"ROLE_USER\"}]", MediaType.APPLICATION_JSON));

        // 5. Удаление старой роли ROLE_USER (DELETE)
        mockServer.expect(requestTo(adminUsersUri + "/" + userId + "/role-mappings/realm"))
                .andExpect(method(HttpMethod.DELETE))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withNoContent());

        // 6. Получение новой роли ROLE_ADMIN
        mockServer.expect(requestTo(adminRolesUri + "/ROLE_ADMIN"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{\"id\": \"role-admin-id\", \"name\": \"ROLE_ADMIN\"}", MediaType.APPLICATION_JSON));

        // 7. Назначение новой роли ROLE_ADMIN (POST)
        mockServer.expect(requestTo(adminUsersUri + "/" + userId + "/role-mappings/realm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer service-admin-token"))
                .andRespond(withNoContent());

        UserResponseDto result = authService.updateUser("super_admin", true, request);

        assertNotNull(result);
        assertEquals(userId, result.getId());
        assertEquals("ROLE_ADMIN", result.getRole());
        mockServer.verify();
    }
}