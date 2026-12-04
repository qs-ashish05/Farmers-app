package com.example.farmersApp.dtos;

import java.math.BigDecimal;

public record CartLineResponse(
        Long productId,
        String productName,
        String imageUrl,
        BigDecimal unitPrice,
        BigDecimal quantity,
        String unit,
        BigDecimal lineTotal) {
}