package com.example.farmersApp.dtos;

import java.util.List;

public record PaymentConfirmation(
        boolean success,
        String message,
        List<CustomerOrderResponse> orders) {
}