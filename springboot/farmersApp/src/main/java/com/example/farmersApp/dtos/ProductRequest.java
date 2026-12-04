package com.example.farmersApp.dtos;

import java.math.BigDecimal;

public record ProductRequest(
        String name,
        String description,
        String category,
        String productType,
        BigDecimal price,
        BigDecimal quantity,
        String unit) {
}