package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.Roles;

public record UserInformationResponse(
        String userId,
        Roles role,
        String fullName,
        String emailId,
        String phoneNumber,
        String addressNumber,
        String addressLine1,
        String addressLine2,
        String state,
        String city,
        String pincode) {
}