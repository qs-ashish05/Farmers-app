package com.example.farmersApp.dtos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GatewayVerificationResponse(
        boolean success,
        String message) {
}