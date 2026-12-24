package com.example.farmersApp.services;

import com.example.farmersApp.dtos.GatewayCreateOrderResponse;
import com.example.farmersApp.dtos.GatewayOrder;
import com.example.farmersApp.dtos.PaymentCheckoutResponse;
import com.example.farmersApp.dtos.PaymentConfirmation;
import com.example.farmersApp.dtos.PaymentReservation;
import com.example.farmersApp.dtos.PaymentVerificationResponse;
import com.example.farmersApp.dtos.RazorpayPaymentVerificationRequest;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.ZoneId;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class OrderPaymentService {

    private static final Logger LOGGER = Logger.getLogger(OrderPaymentService.class.getName());

    private final CustomerOrderService customerOrderService;
    private final RazorpayGatewayService razorpayGatewayService;
    private final ContactDetailsRepository contactDetailsRepository;
    private final EmailNotificationService emailNotificationService;

    public OrderPaymentService(
            CustomerOrderService customerOrderService,
            RazorpayGatewayService razorpayGatewayService,
            ContactDetailsRepository contactDetailsRepository,
            EmailNotificationService emailNotificationService) {
        this.customerOrderService = customerOrderService;
        this.razorpayGatewayService = razorpayGatewayService;
        this.contactDetailsRepository = contactDetailsRepository;
        this.emailNotificationService = emailNotificationService;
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
                    expectedPaise, gatewayOrder.currency(),
                    reservation.expiresAt().atZone(ZoneId.systemDefault()).toInstant(), reservation.orders());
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
        if (confirmation.newlyConfirmed()) {
            sendOrderConfirmationEmails(buyerUserId, confirmation);
        }
        return new PaymentVerificationResponse(true, confirmation.message(), confirmation.orders());
    }

    private void sendOrderConfirmationEmails(String buyerUserId, PaymentConfirmation confirmation) {
        try {
            String email = contactDetailsRepository.findById(buyerUserId)
                    .map(ContactDetails::getEmailId)
                    .filter(value -> value != null && !value.isBlank())
                    .orElse(null);
            if (email == null) {
                LOGGER.warning("No registered email was found for the paid order confirmation.");
                return;
            }
            confirmation.orders().forEach(order -> emailNotificationService.sendOrderConfirmation(email, order));
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "Could not prepare paid order confirmation emails.", exception);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}