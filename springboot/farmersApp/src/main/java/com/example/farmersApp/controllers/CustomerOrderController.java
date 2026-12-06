package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.CustomerOrderResponse;
import com.example.farmersApp.dtos.FarmerSalesResponse;
import com.example.farmersApp.dtos.OrderStatusRequest;
import com.example.farmersApp.dtos.PaymentCheckoutResponse;
import com.example.farmersApp.dtos.PaymentVerificationResponse;
import com.example.farmersApp.dtos.RazorpayPaymentVerificationRequest;
import com.example.farmersApp.services.OrderPaymentService;
import com.example.farmersApp.services.CustomerOrderService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/orders")
public class CustomerOrderController {

    private final CustomerOrderService customerOrderService;
    private final OrderPaymentService orderPaymentService;

    public CustomerOrderController(CustomerOrderService customerOrderService, OrderPaymentService orderPaymentService) {
        this.customerOrderService = customerOrderService;
        this.orderPaymentService = orderPaymentService;
    }

    @PostMapping("/checkout")
    public ResponseEntity<PaymentCheckoutResponse> checkout(
            @RequestAttribute("authenticatedUserId") String buyerUserId) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderPaymentService.startCheckout(buyerUserId));
    }

    @PostMapping("/checkout/{attemptId}/verify")
    public ResponseEntity<PaymentVerificationResponse> verifyPayment(
            @RequestAttribute("authenticatedUserId") String buyerUserId,
            @PathVariable Long attemptId,
            @RequestBody(required = false) RazorpayPaymentVerificationRequest request) {
        return ResponseEntity.ok(orderPaymentService.verifyPayment(buyerUserId, attemptId, request));
    }

    @GetMapping
    public ResponseEntity<List<CustomerOrderResponse>> getBuyerOrders(
            @RequestAttribute("authenticatedUserId") String buyerUserId) {
        return ResponseEntity.ok(customerOrderService.getBuyerOrders(buyerUserId));
    }

    @GetMapping("/seller")
    public ResponseEntity<List<CustomerOrderResponse>> getSellerOrders(
            @RequestAttribute("authenticatedUserId") String sellerUserId) {
        return ResponseEntity.ok(customerOrderService.getSellerOrders(sellerUserId));
    }

    @GetMapping("/seller/{farmerUserId}/sales")
    public ResponseEntity<List<FarmerSalesResponse>> getFarmerSales(
            @RequestAttribute("authenticatedUserId") String authenticatedUserId,
            @PathVariable String farmerUserId) {
        return ResponseEntity.ok(customerOrderService.getFarmerSales(authenticatedUserId, farmerUserId));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<CustomerOrderResponse> getOrder(
            @RequestAttribute("authenticatedUserId") String userId,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(customerOrderService.getOrder(userId, orderId));
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<CustomerOrderResponse> cancelOrder(
            @RequestAttribute("authenticatedUserId") String buyerUserId,
            @PathVariable Long orderId) {
        return ResponseEntity.ok(customerOrderService.cancelOrder(buyerUserId, orderId));
    }

    @PutMapping("/{orderId}/status")
    public ResponseEntity<CustomerOrderResponse> updateSellerStatus(
            @RequestAttribute("authenticatedUserId") String sellerUserId,
            @PathVariable Long orderId,
            @RequestBody(required = false) OrderStatusRequest request) {
        return ResponseEntity.ok(customerOrderService.updateSellerStatus(
                sellerUserId, orderId, request == null ? null : request.status()));
    }
}