package com.example.farmersApp.dtos;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductResponse(
        Long productId,
        String ownerUserId,
        String name,
        String description,
        String category,
        String productType,
        BigDecimal price,
        BigDecimal quantity,
        String unit,
        String imageUrl,
        List<String> imageUrls,
        String sellerCity,
        String sellerState,
        String sellerPincode,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}