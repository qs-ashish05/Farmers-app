package com.example.farmersApp.services;

import com.example.farmersApp.dtos.GatewayCreateOrderResponse;
import com.example.farmersApp.dtos.GatewayOrder;
import com.example.farmersApp.dtos.PaymentCheckoutResponse;
import com.example.farmersApp.dtos.PaymentConfirmation;
import com.example.farmersApp.dtos.PaymentReservation;
import com.example.farmersApp.dtos.PaymentVerificationResponse;
import com.example.farmersApp.dtos.RazorpayPaymentVerificationRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class OrderPaymentService {

    private final CustomerOrderService customerOrderService;
    private final RazorpayGatewayService razorpayGatewayService;

    public OrderPaymentService(
            CustomerOrderService customerOrderService,
            RazorpayGatewayService razorpayGatewayService) {
        this.customerOrderService = customerOrderService;
        this.razorpayGatewayService = razorpayGatewayService;
    }

    public PaymentCheckoutResponse startCheckout(String buyerUserId) {
        PaymentReservation reservation = customerOrderService.reserveCheckout(buyerUserId);
        try {
            GatewayCreateOrderResponse gatewayResponse = razorpayGatewayService.createOrder(reservation.totalAmount());
            GatewayOrder gatewayOrder = gatewayResponse.order();
            long expectedPaise = reservation.totalAmount().movePointRight(2).longValueExact();
            if (gatewayOrder.id() == null || gatewayOrder.amount() == null
                    || gatewayOrder.amount() != expectedPaise
                    || !"INR".equalsIgnoreCase(gatewayOrder.currency())) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        "The Razorpay payment order amount or currency did not match the cart.");
            }
            customerOrderService.attachRazorpayOrder(
                    reservation.paymentAttemptId(), buyerUserId, gatewayOrder.id());
            return new PaymentCheckoutResponse(
                    reservation.paymentAttemptId(), gatewayResponse.key(), gatewayOrder.id(),
                    expectedPaise, gatewayOrder.currency(), reservation.expiresAt(), reservation.orders());
        } catch (RuntimeException exception) {
            try {
                customerOrderService.failPaymentInitiation(reservation.paymentAttemptId(), buyerUserId);
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    public PaymentVerificationResponse verifyPayment(
            String buyerUserId,
            Long attemptId,
            RazorpayPaymentVerificationRequest request) {
        if (request == null || isBlank(request.razorpayOrderId())
                || isBlank(request.razorpayPaymentId()) || isBlank(request.razorpaySignature())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Razorpay payment details are required.");
        }
        customerOrderService.validatePaymentAttempt(attemptId, buyerUserId, request.razorpayOrderId());
        if (!razorpayGatewayService.verifyPayment(
                request.razorpayOrderId(), request.razorpayPaymentId(), request.razorpaySignature())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Razorpay payment signature verification failed.");
        }
        PaymentConfirmation confirmation = customerOrderService.confirmPayment(
                attemptId, buyerUserId, request.razorpayOrderId(), request.razorpayPaymentId());
        if (!confirmation.success()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, confirmation.message());
        }
        return new PaymentVerificationResponse(true, confirmation.message(), confirmation.orders());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}