package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.OrderStatus;
import com.example.farmersApp.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record FarmerSalesResponse(
        Long orderId,
        OrderPartyResponse seller,
        OrderPartyResponse buyer,
        OrderLocationResponse pickupLocation,
        OrderLocationResponse deliveryLocation,
        BigDecimal orderAmount,
        BigDecimal checkoutAmount,
        OrderStatus orderStatus,
        PaymentStatus paymentStatus,
        Long paymentAttemptId,
        String razorpayOrderId,
        String razorpayPaymentId,
        List<CustomerOrderItemResponse> items,
        LocalDateTime createdAt) {
}