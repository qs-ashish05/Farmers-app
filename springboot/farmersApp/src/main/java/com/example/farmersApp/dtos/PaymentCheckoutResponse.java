package com.example.farmersApp.dtos;

import java.time.LocalDateTime;
import java.util.List;

public record PaymentCheckoutResponse(
        Long paymentAttemptId,
        String razorpayKey,
        String razorpayOrderId,
        long amount,
        String currency,
        LocalDateTime expiresAt,
        List<CustomerOrderResponse> orders) {
}