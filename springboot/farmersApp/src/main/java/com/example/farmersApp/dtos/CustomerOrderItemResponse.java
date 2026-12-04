package com.example.farmersApp.dtos;

import java.math.BigDecimal;

public record CustomerOrderItemResponse(
        Long productId,
        String productName,
        String unit,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {
}