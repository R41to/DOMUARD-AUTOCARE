package com.iacademy.pms.controller;

import com.iacademy.pms.request.PasswordUpdateRequest;
import com.iacademy.pms.request.ProfileUpdateRequest;
import com.iacademy.pms.response.UserResponse;
import com.iacademy.pms.service.AccountSecurityService;
import com.iacademy.pms.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/me")
@Tag(name = "2. My profile")
public class UserController {
    private final UserService users;
    private final AccountSecurityService accounts;
    public UserController(UserService users, AccountSecurityService accounts) { this.users = users; this.accounts = accounts; }
    @GetMapping
    @Operation(summary = "Get my profile")
    public UserResponse getProfile() { return users.getUserInfo(); }
    @PutMapping
    @Operation(summary = "Update my name")
    public UserResponse updateProfile(@Valid @RequestBody ProfileUpdateRequest request) {
        return users.updateProfile(request);
    }
    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Change password, then log in again")
    public void changePassword(@Valid @RequestBody PasswordUpdateRequest request) {
        accounts.changePassword(request);
    }
}
