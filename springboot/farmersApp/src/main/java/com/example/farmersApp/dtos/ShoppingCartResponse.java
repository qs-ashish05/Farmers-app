package com.example.farmersApp.dtos;

import java.math.BigDecimal;
import java.util.List;

public record ShoppingCartResponse(List<CartLineResponse> items, BigDecimal totalAmount) {
}