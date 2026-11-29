package com.example.farmersApp.services;

import com.example.farmersApp.dtos.AdminLoginRequest;
import com.example.farmersApp.dtos.AdminLoginResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.UserCredentials;
import com.example.farmersApp.master.repositories.AppUserRepository;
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
    private AppUserRepository appUserRepository;

    @Autowired
    private AdminSessionService adminSessionService;

    @Transactional(transactionManager = "masterTransactionManager")
    public AdminLoginResponse login(AdminLoginRequest request) {
        if (request == null) {
            return invalidCredentialsResponse();
        }
        return login(request.getUsername(), request.getPassword());
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public AdminLoginResponse login(String userId, String password) {
        if (userId == null || password == null || userId.isBlank() || password.isEmpty()) {
            return AdminLoginResponse.builder()
                    .success(false)
                    .message("User ID and password are required.")
                    .build();
        }

        UserCredentials credentials = userCredentialsRepository.findById(userId)
                .orElse(null);

        if (credentials == null
                || !credentials.isActive()
                || !PasswordUtil.matches(password, credentials.getPassword())) {
            return invalidCredentialsResponse();
        }

        if (PasswordUtil.needsRehash(credentials.getPassword())) {
            String upgradedHash = PasswordUtil.hash(password);
            credentials.setPassword(upgradedHash);
            userCredentialsRepository.save(credentials);
            AppUser appUser = appUserRepository.findById(userId).orElse(null);
            if (appUser != null) {
                appUser.setHashedPassword(upgradedHash);
                appUserRepository.save(appUser);
            }
        }

        String token = adminSessionService.createSession(credentials.getUserId(), credentials.getRole());
        return AdminLoginResponse.builder()
                .success(true)
                .message("Login successful.")
                .token(token)
                .userId(credentials.getUserId())
                .role(credentials.getRole().name())
                .build();
    }

    private AdminLoginResponse invalidCredentialsResponse() {
        return AdminLoginResponse.builder()
                .success(false)
                .message("Invalid credentials.")
                .build();
    }
}
