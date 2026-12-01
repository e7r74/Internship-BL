package com.bitlab.internship.service;

import com.bitlab.internship.dto.auth.*;

public interface AuthService {
    TokenResponseDto login(LoginRequestDto requestDto);
    TokenResponseDto refreshToken(RefreshTokenRequestDto requestDto);
    UserResponseDto registerUser(RegisterUserRequestDto request);
    UserResponseDto updateUser(String currentUsername, boolean isAdmin, UpdateUserRequestDto request);
}
