package com.example.farmersApp.dtos;

public record OrderPartyResponse(
        String userId,
        String fullName,
        String email,
        String phoneNumber) {
}