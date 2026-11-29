package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.AdminLoginResponse;
import com.example.farmersApp.dtos.UserLoginRequest;
import com.example.farmersApp.services.AdminAuthService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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
}