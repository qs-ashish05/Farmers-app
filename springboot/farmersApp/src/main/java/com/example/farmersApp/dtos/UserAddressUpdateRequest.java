package com.example.farmersApp.dtos;

public record UserAddressUpdateRequest(
        String addressLine1,
        String addressLine2,
        String state,
        String city,
        String pincode) {
}