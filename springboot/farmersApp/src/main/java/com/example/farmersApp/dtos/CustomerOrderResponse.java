package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.OrderStatus;
import com.example.farmersApp.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CustomerOrderResponse(
        Long orderId,
        String buyerUserId,
        String sellerUserId,
        Long paymentAttemptId,
        String razorpayOrderId,
        String razorpayPaymentId,
        OrderStatus status,
        PaymentStatus paymentStatus,
        BigDecimal totalAmount,
        String shippingLine1,
        String shippingLine2,
        String shippingCity,
        String shippingState,
        String shippingPincode,
        List<CustomerOrderItemResponse> items,
        LocalDateTime createdAt) {
}