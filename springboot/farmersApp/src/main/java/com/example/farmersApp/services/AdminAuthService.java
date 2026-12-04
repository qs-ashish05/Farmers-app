package com.example.farmersApp.services;

import com.example.farmersApp.dtos.AdminLoginRequest;
import com.example.farmersApp.dtos.AdminLoginResponse;
import com.example.farmersApp.dtos.FarmerProfileResponse;
import com.example.farmersApp.dtos.PasswordChangeResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.UserCredentials;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.UserCredentialsRepository;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class AdminAuthService {

    @Autowired
    private UserCredentialsRepository userCredentialsRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private RequestRepository requestRepository;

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
                || !password.equals(credentials.getPassword())) {
            return invalidCredentialsResponse();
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

    @Transactional(transactionManager = "masterTransactionManager")
    public PasswordChangeResponse changePassword(String userId, String currentPassword, String newPassword) {
        if (userId == null || userId.isBlank() || currentPassword == null || currentPassword.isEmpty()
                || newPassword == null || newPassword.isBlank()) {
            return new PasswordChangeResponse(false, "Current and new passwords are required.");
        }

        UserCredentials credentials = userCredentialsRepository.findById(userId).orElse(null);
        if (credentials == null || !credentials.isActive()
                || !currentPassword.equals(credentials.getPassword())) {
            return new PasswordChangeResponse(false, "Current password is incorrect.");
        }
        if (newPassword.equals(credentials.getPassword())) {
            return new PasswordChangeResponse(false, "New password must be different from the current password.");
        }

        credentials.setPassword(newPassword);
        userCredentialsRepository.save(credentials);

        AppUser appUser = appUserRepository.findById(userId).orElse(null);
        if (appUser != null) {
            appUser.setPassword(newPassword);
            appUserRepository.save(appUser);
        }

        return new PasswordChangeResponse(true, "Password changed successfully.");
    }

    public Optional<FarmerProfileResponse> getFarmerProfile(String userId) {
        AppUser appUser = appUserRepository.findById(userId).orElse(null);
        if (appUser == null || appUser.getRole() != Roles.FARMER
                || appUser.getPanNumber() == null || appUser.getPanNumber().isBlank()) {
            return Optional.empty();
        }

        return requestRepository.findFirstByPanNumberIgnoreCaseOrderByRequesIdDesc(appUser.getPanNumber())
                .map(registration -> {
                    String fullName = Stream.of(registration.getFirstName(), registration.getLastName())
                            .filter(name -> name != null && !name.isBlank())
                            .map(String::trim)
                            .collect(Collectors.joining(" "));
                    return new FarmerProfileResponse(fullName, appUser.getPanNumber());
                });
    }

    private AdminLoginResponse invalidCredentialsResponse() {
        return AdminLoginResponse.builder()
                .success(false)
                .message("Invalid credentials.")
                .build();
    }
}
