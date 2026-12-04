package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.OrderStatus;

public record OrderStatusRequest(OrderStatus status) {
}