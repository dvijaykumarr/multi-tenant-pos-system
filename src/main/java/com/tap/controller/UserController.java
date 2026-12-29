package com.tap.controller;


import com.tap.configuration.AccessRules;
import com.tap.exceptions.UserException;
import com.tap.mapper.UserMapper;
import com.tap.modal.User;
import com.tap.payload.dto.UserDto;
import com.tap.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Tag(name = "Users", description = "Current user profile and tenant-scoped user lookup")
public class UserController {

    private final UserService userService;

    @GetMapping("/profile")
    @PreAuthorize(AccessRules.ANY_USER)
    @Operation(summary = "Get current user profile -- Access: Any Authenticated User")
    public ResponseEntity<UserDto> getUserProfile(
            @Parameter(hidden = true) @RequestHeader("Authorization") String jwt
    ) throws UserException {
        User user = userService.getUserFromJwtToken(jwt);
        return ResponseEntity.ok(UserMapper.toDto(user));
    }

    @GetMapping("/{id}")
    @PreAuthorize(AccessRules.BRANCH_LEVEL)
    @Operation(summary = "Get user by ID -- Access: Store Owner / Store Manager / Branch Manager")
    public ResponseEntity<UserDto> getUserById(
            @Parameter(hidden = true) @RequestHeader("Authorization") String jwt,
            @PathVariable @Positive(message = "User ID must be positive") Long id
    ) throws UserException, Exception {
        User user = userService.getUserById(id);

        return ResponseEntity.ok(UserMapper.toDto(user));
    }




}
