package com.tap.service.impl;

import com.tap.configuration.JwtProvider;
import com.tap.domain.UserRole;
import com.tap.exceptions.UserException;
import com.tap.modal.User;
import com.tap.payload.dto.UserDto;
import com.tap.payload.response.AuthResponse;
import com.tap.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private UserRepository userRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtProvider jwtProvider;
    @Mock private CustomUserImplementation customUserImplementation;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    void signup_forcesRoleToStoreAdminEvenWhenRoleAdminRequested() throws Exception {
        UserDto dto = new UserDto();
        dto.setFullName("Mallory");
        dto.setEmail("mallory@example.com");
        dto.setPassword("Secret@123");
        dto.setRole(UserRole.ROLE_ADMIN); // privilege escalation attempt

        when(userRepository.findByEmail("mallory@example.com")).thenReturn(null);
        when(passwordEncoder.encode("Secret@123")).thenReturn("$2a$encoded");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(42L);
            return u;
        });
        when(jwtProvider.generateToken(any())).thenReturn("mock-jwt-token");

        AuthResponse res = authService.signup(dto);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isEqualTo(UserRole.ROLE_STORE_ADMIN);
        assertThat(res.getUser().getRole()).isEqualTo(UserRole.ROLE_STORE_ADMIN);
        assertThat(res.getJwt()).isEqualTo("mock-jwt-token");
    }

    @Test
    void forgotAndResetPassword_validatesExpiryAndUpdatesEncodedPassword() throws Exception {
        User user = new User();
        user.setId(10L);
        user.setEmail("owner@example.com");
        user.setPassword("old-hash");

        when(userRepository.findByEmail("owner@example.com")).thenReturn(user);
        Map<String, String> forgotRes = authService.forgotPassword("owner@example.com");

        assertThat(forgotRes.get("message")).contains("Password reset instructions");
        assertThat(user.getResetToken()).isNotBlank();
        assertThat(user.getResetTokenExpiry()).isAfter(LocalDateTime.now());

        String validToken = user.getResetToken();
        when(userRepository.findByResetToken(validToken)).thenReturn(user);
        when(passwordEncoder.encode("NewPass@123")).thenReturn("new-hash");

        Map<String, String> resetRes = authService.resetPassword(validToken, "NewPass@123");
        assertThat(resetRes.get("message")).isEqualTo("Password reset successfully");
        assertThat(user.getPassword()).isEqualTo("new-hash");
        assertThat(user.getResetToken()).isNull();
        assertThat(user.getResetTokenExpiry()).isNull();

        // Expired token rejection
        User expiredUser = new User();
        expiredUser.setResetToken("expired-tok");
        expiredUser.setResetTokenExpiry(LocalDateTime.now().minusMinutes(5));
        when(userRepository.findByResetToken("expired-tok")).thenReturn(expiredUser);

        assertThatThrownBy(() -> authService.resetPassword("expired-tok", "NewPass@123"))
                .isInstanceOf(UserException.class)
                .hasMessageContaining("Invalid or expired");
    }
}
