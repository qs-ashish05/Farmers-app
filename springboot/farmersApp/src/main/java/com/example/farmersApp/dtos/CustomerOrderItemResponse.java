package com.example.farmersApp.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record CustomerOrderItemResponse(
        Long productId,
        String productName,
        String unit,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        LocalDate confirmedDate,
        LocalTime confirmedTime) {
}