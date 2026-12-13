package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.UserAddressUpdateRequest;
import com.example.farmersApp.dtos.UserInformationResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.services.UserProfileService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserProfileService userProfileService;

    public UserController(UserProfileService userProfileService) {
        this.userProfileService = userProfileService;
    }

    @GetMapping
    public ResponseEntity<UserInformationResponse> getUserInformation(
            @RequestParam String emailId,
            @RequestAttribute("authenticatedUserId") String authenticatedUserId,
            @RequestAttribute("authenticatedUserRole") Roles role) {
        if (role != Roles.ADMIN
                && (role != Roles.USER || !authenticatedUserId.equalsIgnoreCase(emailId.trim()))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        return userProfileService.getUserInformation(emailId)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @PutMapping("/address")
    public ResponseEntity<UserInformationResponse> updateUserAddress(
            @RequestBody UserAddressUpdateRequest addressRequest,
            @RequestAttribute("authenticatedUserId") String authenticatedUserId,
            @RequestAttribute("authenticatedUserRole") Roles role) {
        if (role != Roles.USER) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        return userProfileService.updateUserAddress(authenticatedUserId, addressRequest)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}