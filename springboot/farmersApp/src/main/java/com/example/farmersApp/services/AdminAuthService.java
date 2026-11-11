package com.example.farmersApp.services;

import com.example.farmersApp.dtos.AdminLoginRequest;
import com.example.farmersApp.dtos.AdminLoginResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.UserCredentials;
import com.example.farmersApp.master.repositories.UserCredentialsRepository;
import com.example.farmersApp.utils.PasswordUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AdminAuthService {

    @Autowired
    private UserCredentialsRepository userCredentialsRepository;

    @Autowired
    private AdminSessionService adminSessionService;

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public AdminLoginResponse login(AdminLoginRequest request) {
        if (request.getUsername() == null || request.getPassword() == null) {
            return AdminLoginResponse.builder()
                    .success(false)
                    .message("Username and password are required.")
                    .build();
        }

        UserCredentials credentials = userCredentialsRepository.findById(request.getUsername())
                .orElse(null);

        if (credentials == null
                || !credentials.isActive()
                || !PasswordUtil.matches(request.getPassword(), credentials.getPassword())) {
            return AdminLoginResponse.builder()
                    .success(false)
                    .message("Invalid credentials.")
                    .build();
        }

        String token = adminSessionService.createSession(credentials.getUserId());
        return AdminLoginResponse.builder()
                .success(true)
                .message("Login successful.")
                .token(token)
                .userId(credentials.getUserId())
                .role(credentials.getRole().name())
                .build();
    }
}
