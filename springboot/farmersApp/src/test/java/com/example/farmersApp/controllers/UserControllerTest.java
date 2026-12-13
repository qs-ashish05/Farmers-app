package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.UserAddressUpdateRequest;
import com.example.farmersApp.dtos.UserInformationResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.services.UserProfileService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserControllerTest {

    @Mock
    private UserProfileService userProfileService;

    @InjectMocks
    private UserController userController;

    @Test
    void userCanRetrieveOnlyTheirOwnProfile() {
        UserInformationResponse profile = new UserInformationResponse(
                "buyer@example.com", Roles.USER, "Buyer", "buyer@example.com", "+15551234567",
                "ADDR-123", "12 Main Road", null, "State", "City", "12345");
        when(userProfileService.getUserInformation("buyer@example.com")).thenReturn(Optional.of(profile));

        var response = userController.getUserInformation(
                "buyer@example.com", "buyer@example.com", Roles.USER);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(profile, response.getBody());
    }

    @Test
    void userCannotRetrieveAnotherUsersProfile() {
        var response = userController.getUserInformation(
                "other@example.com", "buyer@example.com", Roles.USER);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verifyNoInteractions(userProfileService);
    }

    @Test
    void adminCanRetrieveUserProfileByEmail() {
        UserInformationResponse profile = new UserInformationResponse(
                "buyer@example.com", Roles.USER, "Buyer", "buyer@example.com", null,
                "ADDR-123", "12 Main Road", null, "State", "City", "12345");
        when(userProfileService.getUserInformation("buyer@example.com")).thenReturn(Optional.of(profile));

        var response = userController.getUserInformation(
                "buyer@example.com", "admin", Roles.ADMIN);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(userProfileService).getUserInformation("buyer@example.com");
    }

    @Test
    void userCanUpdateTheirOwnAddress() {
        UserInformationResponse updatedProfile = new UserInformationResponse(
                "buyer@example.com", Roles.USER, "Buyer", "buyer@example.com", null,
                "ADDR-123", "New Road", null, "New State", "New City", "54321");
        UserAddressUpdateRequest request = new UserAddressUpdateRequest(
                "New Road", null, "New State", "New City", "54321");
        when(userProfileService.updateUserAddress("buyer@example.com", request))
                .thenReturn(Optional.of(updatedProfile));

        var response = userController.updateUserAddress(request, "buyer@example.com", Roles.USER);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(updatedProfile, response.getBody());
    }

    @Test
    void farmerCannotUseUserAddressUpdateEndpoint() {
        var response = userController.updateUserAddress(
                new UserAddressUpdateRequest("Road", null, "State", "City", "12345"),
                "farmer-123", Roles.FARMER);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verifyNoInteractions(userProfileService);
    }
}