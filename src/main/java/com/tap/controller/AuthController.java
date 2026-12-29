package com.tap.controller;

import com.tap.exceptions.UserException;
import com.tap.payload.dto.UserDto;
import com.tap.payload.response.AuthResponse;
import com.tap.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
@SecurityRequirements
@Tag(name = "Authentication", description = "Public signup, JWT login, and password reset endpoints")
public class AuthController {
    private final AuthService authService;

    @PostMapping("/signup")
    @Operation(summary = "Register store owner -- Access: Public", description = "Always creates ROLE_STORE_ADMIN regardless of submitted role")
    public ResponseEntity<AuthResponse> signupHandler(@Valid @RequestBody UserDto userDto) throws UserException {
        return ResponseEntity.ok(
                authService.signup(userDto)
        );
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate and issue JWT -- Access: Public", description = "Verifies BCrypt password and returns Bearer JWT + user profile")
    public ResponseEntity<AuthResponse> loginHandler(
            @Valid @RequestBody UserDto userDto
    ) throws UserException {
        return ResponseEntity.ok(
                authService.login(userDto)
        );
    }

    @PostMapping("/forgot-password")
    @Operation(summary = "Request password reset link -- Access: Public")
    public ResponseEntity<Map<String, String>> forgotPasswordHandler(
            @Valid @RequestBody ForgotPasswordRequest request
    ) throws UserException {
        return ResponseEntity.ok(authService.forgotPassword(request.getEmail()));
    }

    @PostMapping("/reset-password")
    @Operation(summary = "Reset password with token -- Access: Public")
    public ResponseEntity<Map<String, String>> resetPasswordHandler(
            @Valid @RequestBody ResetPasswordRequest request
    ) throws UserException {
        return ResponseEntity.ok(authService.resetPassword(request.getToken(), request.getPassword()));
    }

    @Data
    public static class ForgotPasswordRequest {
        @NotBlank(message = "Email is required")
        @Email(message = "Email should be valid")
        private String email;
    }

    @Data
    public static class ResetPasswordRequest {
        @NotBlank(message = "Token is required")
        private String token;

        @NotBlank(message = "Password is required")
        @Size(min = 6, message = "Password must be at least 6 characters")
        private String password;
    }
}
