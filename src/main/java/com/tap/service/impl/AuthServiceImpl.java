package com.tap.service.impl;

import com.tap.configuration.JwtProvider;
import com.tap.domain.UserRole;
import com.tap.exceptions.UserException;
import com.tap.mapper.UserMapper;
import com.tap.modal.User;
import com.tap.payload.dto.UserDto;
import com.tap.payload.response.AuthResponse;
import com.tap.repository.UserRepository;
import com.tap.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final CustomUserImplementation customUserImplementation;

    @Autowired(required = false)
    private JavaMailSender javaMailSender;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${spring.mail.username:}")
    private String mailFrom;

    @Override
    public AuthResponse signup(UserDto userDto) throws UserException {
        if (userDto.getFullName() == null || userDto.getFullName().isBlank()) {
            throw new IllegalArgumentException("Full name is required");
        }
        if (userDto.getPassword() == null || userDto.getPassword().length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }
        User user = userRepository.findByEmail(userDto.getEmail());
        if(user != null){
            throw new UserException("email is already registered !");
        }

        // REMOVED: if(userDto.getRole().equals(UserRole.ROLE_ADMIN)) { throw ... }
        final UserRole assignedRole = UserRole.ROLE_STORE_ADMIN;          // ADDED

        User newUser = new User();
        newUser.setEmail(userDto.getEmail());
        newUser.setPassword(passwordEncoder.encode(userDto.getPassword()));
        newUser.setFullName(userDto.getFullName());
        newUser.setPhone(userDto.getPhone());
        newUser.setRole(assignedRole);                                    // CHANGED (was userDto.getRole())
        newUser.setLastLogin(LocalDateTime.now());
        newUser.setCreatedAt(LocalDateTime.now());

        User savedUser = userRepository.save(newUser);

        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDto.getEmail(),
                userDto.getPassword(),
                Collections.singletonList(new SimpleGrantedAuthority(assignedRole.name()))  // CHANGED
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = jwtProvider.generateToken(authentication);

        AuthResponse authResponse = new AuthResponse();
        authResponse.setJwt(jwt);
        authResponse.setMessage("Registered Successfully!");
        authResponse.setUser(UserMapper.toDto(savedUser));

        return authResponse;
    }

    @Override
    public AuthResponse login(UserDto userDto) throws UserException {

        String email = userDto.getEmail();
        String password = userDto.getPassword();
        Authentication authentication = authenticate(email, password);

        SecurityContextHolder.getContext().setAuthentication(authentication);

        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        String role = authorities.iterator().next().getAuthority();

        String jwt = jwtProvider.generateToken(authentication);

        User user = userRepository.findByEmail(email);
        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);

        AuthResponse authResponse = new AuthResponse();
        authResponse.setJwt(jwt);
        authResponse.setMessage("Login Successfully!");
        authResponse.setUser(UserMapper.toDto(user));
        return authResponse;
    }

    private Authentication authenticate(String email, String password) throws UserException {

        UserDetails userDetails = customUserImplementation.loadUserByUsername(email);

        if(userDetails == null){
            throw new UserException("email id does not exist" + email);
        }

        if(!passwordEncoder.matches(password, userDetails.getPassword())){
            throw new UserException("Password doesn't match");
        }

        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> forgotPassword(String email) throws UserException {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        User user = userRepository.findByEmail(email.trim());
        if (user == null) {
            throw new UserException("No account found with email: " + email.trim());
        }

        String token = UUID.randomUUID().toString();
        user.setResetToken(token);
        user.setResetTokenExpiry(LocalDateTime.now().plusHours(1));
        userRepository.save(user);

        String resetLink = frontendUrl + "/auth/reset-password?token=" + token;
        if (javaMailSender != null && mailFrom != null && !mailFrom.isBlank()) {
            try {
                SimpleMailMessage msg = new SimpleMailMessage();
                msg.setFrom(mailFrom);
                msg.setTo(user.getEmail());
                msg.setSubject("POS System - Password Reset Request");
                msg.setText("Click the link below to reset your password (valid for 1 hour):\n" + resetLink);
                javaMailSender.send(msg);
            } catch (Exception ex) {
                log.warn("Failed to send password reset email to {}: {}", user.getEmail(), ex.getMessage());
            }
        } else {
            log.info("Mail not configured; password reset link for {} generated", user.getEmail());
        }

        return Map.of("message", "Password reset instructions sent to your email.");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, String> resetPassword(String token, String newPassword) throws UserException {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Reset token is required");
        }
        if (newPassword == null || newPassword.length() < 6) {
            throw new IllegalArgumentException("Password must be at least 6 characters");
        }

        User user = userRepository.findByResetToken(token.trim());
        if (user == null || user.getResetTokenExpiry() == null
                || user.getResetTokenExpiry().isBefore(LocalDateTime.now())) {
            throw new UserException("Invalid or expired password reset token");
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        user.setResetToken(null);
        user.setResetTokenExpiry(null);
        userRepository.save(user);

        return Map.of("message", "Password reset successfully");
    }

}


//package com.tap.service.impl;
//
//import com.tap.configuration.JwtProvider;
//import com.tap.domain.UserRole;
//import com.tap.exceptions.UserException;
//import com.tap.mapper.UserMapper;
//import com.tap.modal.User;
//import com.tap.payload.dto.UserDto;
//import com.tap.payload.response.AuthResponse;
//import com.tap.repository.UserRepository;
//import com.tap.service.AuthService;
//import lombok.RequiredArgsConstructor;
//import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
//import org.springframework.security.core.Authentication;
//import org.springframework.security.core.GrantedAuthority;
//import org.springframework.security.core.context.SecurityContextHolder;
//import org.springframework.security.core.userdetails.UserDetails;
//import org.springframework.security.crypto.password.PasswordEncoder;
//import org.springframework.stereotype.Service;
//
//import java.time.LocalDateTime;
//import java.util.Collection;
//import java.util.Collections;
//
//@Service
//@RequiredArgsConstructor
//public class AuthServiceImpl implements AuthService {
//
//    //we don't need to annotate with @Autowired as we are using @RequiredArgsConstructor from lombok
//    private final UserRepository userRepository;
//    private final PasswordEncoder passwordEncoder;
//    private final JwtProvider jwtProvider;
//    private final CustomUserImplementation customUserImplementation;
//
//    @Override
//    public AuthResponse signup(UserDto userDto) throws UserException {
//        User user = userRepository.findByEmail(userDto.getEmail());
//        if(user != null){
//            throw new UserException("email is already registered !");
//        }
//        if(userDto.getRole().equals(UserRole.ROLE_ADMIN)){
//            throw  new UserException("role admin is not allowed !");
//        }
//
//        User newUser = new User();
//        newUser.setEmail(userDto.getEmail());
//        newUser.setPassword(passwordEncoder.encode(userDto.getPassword()));
//        newUser.setFullName(userDto.getFullName());
//        newUser.setPhone(userDto.getPhone());
//        newUser.setRole(userDto.getRole());
//        newUser.setLastLogin(LocalDateTime.now());
//        newUser.setCreatedAt(LocalDateTime.now());
//
//        User savedUser = userRepository.save(newUser);
//
//        Authentication authentication =
//                new UsernamePasswordAuthenticationToken(userDto.getEmail(), userDto.getPassword());
//
//        SecurityContextHolder.getContext().setAuthentication(authentication);
//
//        String jwt = jwtProvider.genrateToken(authentication);
//
//
////        Authentication authentication = authenticate(userDto.getEmail(), userDto.getPassword());
////        SecurityContextHolder.getContext().setAuthentication(authentication);
////
////        String jwt = jwtProvider.genrateToken(authentication);
//
//
//        AuthResponse authResponse = new AuthResponse();
//        authResponse.setJwt(jwt);
//        authResponse.setMessage("Registered Successfully!");
//        authResponse.setUser(UserMapper.toDto(savedUser));
//
//        return authResponse;
//    }
//
//    @Override
//    public AuthResponse login(UserDto userDto) throws UserException {
//
//        String email = userDto.getEmail();
//        String password = userDto.getPassword();
//        Authentication authentication = authenticate(email,password);
//
//        SecurityContextHolder.getContext().setAuthentication(authentication);
//
//        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
//
//        String role = authorities.iterator().next().getAuthority();
//
//        String jwt = jwtProvider.genrateToken(authentication);
//
//        User user = userRepository.findByEmail(email);
//
//        user.setLastLogin(LocalDateTime.now());
//        userRepository.save(user);
//
//        AuthResponse authResponse = new AuthResponse();
//        authResponse.setJwt(jwt);
//        authResponse.setMessage("Login Successfully!");
//        authResponse.setUser(UserMapper.toDto(user));
//        return authResponse;
//    }
//
//    private Authentication authenticate(String email, String password) throws UserException {
//
//        UserDetails userDetails = customUserImplementation.loadUserByUsername(email);
//
//        if(userDetails == null){
//            throw  new UserException("email id does not exist" + email);
//        }
//
//        if(!passwordEncoder.matches(password, userDetails.getPassword())){
//            throw new UserException("Password doesn't match");
//        }
//
//
//
//        return new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
//    }
//}
