package com.example.farmersApp.dtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductResponse(
        Long productId,
        String ownerUserId,
        String name,
        String description,
        String category,
        BigDecimal price,
        BigDecimal quantity,
        String unit,
        String imageUrl,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}