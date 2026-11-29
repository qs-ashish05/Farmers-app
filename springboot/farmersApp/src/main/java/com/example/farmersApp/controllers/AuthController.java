package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.AdminLoginResponse;
import com.example.farmersApp.dtos.FarmerProfileResponse;
import com.example.farmersApp.dtos.PasswordChangeRequest;
import com.example.farmersApp.dtos.PasswordChangeResponse;
import com.example.farmersApp.dtos.UserLoginRequest;
import com.example.farmersApp.services.AdminAuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AdminAuthService adminAuthService;

    public AuthController(AdminAuthService adminAuthService) {
        this.adminAuthService = adminAuthService;
    }

    @PostMapping("/login")
    public ResponseEntity<AdminLoginResponse> login(@RequestBody(required = false) UserLoginRequest request) {
        AdminLoginResponse response = request == null
                ? adminAuthService.login((String) null, null)
                : adminAuthService.login(request.userId(), request.password());
        return ResponseEntity.status(response.isSuccess() ? HttpStatus.OK : HttpStatus.UNAUTHORIZED).body(response);
    }

    @GetMapping("/profile")
    public ResponseEntity<FarmerProfileResponse> profile(
            @RequestAttribute("authenticatedUserId") String userId) {
        return adminAuthService.getFarmerProfile(userId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/password")
    public ResponseEntity<PasswordChangeResponse> changePassword(
            @RequestAttribute("authenticatedUserId") String userId,
            @RequestBody(required = false) PasswordChangeRequest request) {
        PasswordChangeResponse response = request == null
                ? new PasswordChangeResponse(false, "Current and new passwords are required.")
                : adminAuthService.changePassword(userId, request.currentPassword(), request.newPassword());
        return ResponseEntity.status(response.success() ? HttpStatus.OK : HttpStatus.BAD_REQUEST).body(response);
    }
}