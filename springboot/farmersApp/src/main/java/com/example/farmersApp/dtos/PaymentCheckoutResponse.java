package com.example.farmersApp.dtos;

import java.time.Instant;
import java.util.List;

public record PaymentCheckoutResponse(
        Long paymentAttemptId,
        String razorpayKey,
        String razorpayOrderId,
        long amount,
        String currency,
        Instant expiresAt,
        List<CustomerOrderResponse> orders) {
}