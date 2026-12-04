package com.example.farmersApp.dtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record PaymentReservation(
        Long paymentAttemptId,
        BigDecimal totalAmount,
        LocalDateTime expiresAt,
        List<CustomerOrderResponse> orders) {
}