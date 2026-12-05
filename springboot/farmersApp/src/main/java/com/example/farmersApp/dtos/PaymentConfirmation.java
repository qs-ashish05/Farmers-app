package com.example.farmersApp.dtos;

import java.util.List;

public record PaymentConfirmation(
        boolean success,
        String message,
        List<CustomerOrderResponse> orders,
        boolean newlyConfirmed) {

    public PaymentConfirmation(boolean success, String message, List<CustomerOrderResponse> orders) {
        this(success, message, orders, false);
    }
}