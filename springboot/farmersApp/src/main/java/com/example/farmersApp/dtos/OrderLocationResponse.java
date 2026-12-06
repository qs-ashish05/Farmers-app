package com.example.farmersApp.dtos;

public record OrderLocationResponse(
        String line1,
        String line2,
        String city,
        String state,
        String pincode) {
}