package com.example.farmersApp.dtos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GatewayCreateOrderResponse(
        boolean success,
        String key,
        GatewayOrder order,
        String message) {
}