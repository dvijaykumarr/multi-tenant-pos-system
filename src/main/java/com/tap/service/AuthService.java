package com.tap.service;

import com.tap.exceptions.UserException;
import com.tap.payload.dto.UserDto;
import com.tap.payload.response.AuthResponse;

import java.util.Map;

public interface AuthService {

    AuthResponse signup(UserDto userDto) throws UserException;
    AuthResponse login(UserDto userDto) throws UserException;
    Map<String, String> forgotPassword(String email) throws UserException;
    Map<String, String> resetPassword(String token, String newPassword) throws UserException;
}
