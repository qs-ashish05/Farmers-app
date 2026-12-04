package com.example.farmersApp.dtos;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record GatewayOrder(
        String id,
        Long amount,
        String currency,
        String status) {
}