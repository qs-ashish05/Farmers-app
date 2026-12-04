package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.CartQuantityRequest;
import com.example.farmersApp.dtos.ShoppingCartResponse;
import com.example.farmersApp.services.ShoppingCartService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cart")
public class ShoppingCartController {

    private final ShoppingCartService shoppingCartService;

    public ShoppingCartController(ShoppingCartService shoppingCartService) {
        this.shoppingCartService = shoppingCartService;
    }

    @GetMapping
    public ResponseEntity<ShoppingCartResponse> getCart(
            @RequestAttribute("authenticatedUserId") String buyerUserId) {
        return ResponseEntity.ok(shoppingCartService.getCart(buyerUserId));
    }

    @PutMapping("/items/{productId}")
    public ResponseEntity<ShoppingCartResponse> setItemQuantity(
            @RequestAttribute("authenticatedUserId") String buyerUserId,
            @PathVariable Long productId,
            @RequestBody(required = false) CartQuantityRequest request) {
        return ResponseEntity.ok(shoppingCartService.setItemQuantity(
                buyerUserId, productId, request == null ? null : request.quantity()));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<ShoppingCartResponse> removeItem(
            @RequestAttribute("authenticatedUserId") String buyerUserId,
            @PathVariable Long productId) {
        return ResponseEntity.ok(shoppingCartService.removeItem(buyerUserId, productId));
    }

    @DeleteMapping("/items")
    public ResponseEntity<ShoppingCartResponse> clearCart(
            @RequestAttribute("authenticatedUserId") String buyerUserId) {
        return ResponseEntity.ok(shoppingCartService.clearCart(buyerUserId));
    }
}