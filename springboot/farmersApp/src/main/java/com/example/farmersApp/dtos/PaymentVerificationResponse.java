package com.example.farmersApp.dtos;

import java.util.List;

public record PaymentVerificationResponse(
        boolean success,
        String message,
        List<CustomerOrderResponse> orders) {
}