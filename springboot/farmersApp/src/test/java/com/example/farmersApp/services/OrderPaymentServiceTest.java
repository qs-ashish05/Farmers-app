package com.example.farmersApp.services;

import com.example.farmersApp.dtos.GatewayCreateOrderResponse;
import com.example.farmersApp.dtos.GatewayOrder;
import com.example.farmersApp.dtos.CustomerOrderResponse;
import com.example.farmersApp.dtos.PaymentConfirmation;
import com.example.farmersApp.dtos.PaymentReservation;
import com.example.farmersApp.dtos.RazorpayPaymentVerificationRequest;
import com.example.farmersApp.enums.OrderStatus;
import com.example.farmersApp.enums.PaymentStatus;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPaymentServiceTest {

    @Mock
    private CustomerOrderService customerOrderService;

    @Mock
    private RazorpayGatewayService razorpayGatewayService;

    @Mock
    private ContactDetailsRepository contactDetailsRepository;

    @Mock
    private EmailNotificationService emailNotificationService;

    @InjectMocks
    private OrderPaymentService orderPaymentService;

    @Test
    void createsGatewayOrderForServerCalculatedReservationAmount() {
        LocalDateTime expiresAt = LocalDateTime.now().plusMinutes(10);
        PaymentReservation reservation = new PaymentReservation(
                17L, new BigDecimal("25.50"), expiresAt, List.of());
        when(customerOrderService.reserveCheckout("buyer-1")).thenReturn(reservation);
        when(razorpayGatewayService.createOrder(new BigDecimal("25.50"))).thenReturn(
                new GatewayCreateOrderResponse(true, "rzp_test_public", new GatewayOrder("order_17", 2550L, "INR", "created"), null));

        var response = orderPaymentService.startCheckout("buyer-1");

        assertEquals(17L, response.paymentAttemptId());
        assertEquals(2550L, response.amount());
        assertEquals("order_17", response.razorpayOrderId());
        assertEquals(expiresAt.atZone(ZoneId.systemDefault()).toInstant(), response.expiresAt());
        assertTrue(response.expiresAt().toString().endsWith("Z"),
                "Checkout expiration must be an unambiguous UTC timestamp.");
        verify(customerOrderService).attachRazorpayOrder(17L, "buyer-1", "order_17");
    }

    @Test
    void releasesReservationWhenGatewayReturnsAnUnexpectedAmount() {
        when(customerOrderService.reserveCheckout("buyer-1")).thenReturn(new PaymentReservation(
                18L, new BigDecimal("10.00"), LocalDateTime.now().plusMinutes(10), List.of()));
        when(razorpayGatewayService.createOrder(new BigDecimal("10.00"))).thenReturn(
                new GatewayCreateOrderResponse(true, "rzp_test_public", new GatewayOrder("order_18", 100L, "INR", "created"), null));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> orderPaymentService.startCheckout("buyer-1"));

        assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
        verify(customerOrderService).failPaymentInitiation(18L, "buyer-1");
        verify(customerOrderService, never()).attachRazorpayOrder(18L, "buyer-1", "order_18");
    }

    @Test
    void verifiesSignatureBeforeConfirmingPayment() {
        var request = new RazorpayPaymentVerificationRequest("order_19", "pay_19", "signed");
        when(razorpayGatewayService.verifyPayment("order_19", "pay_19", "signed")).thenReturn(true);
        when(customerOrderService.confirmPayment(19L, "buyer-1", "order_19", "pay_19"))
                .thenReturn(new PaymentConfirmation(true, "Payment verified.", List.of()));

        var response = orderPaymentService.verifyPayment("buyer-1", 19L, request);

        assertEquals(true, response.success());
        verify(customerOrderService).validatePaymentAttempt(19L, "buyer-1", "order_19");
        verify(customerOrderService).confirmPayment(19L, "buyer-1", "order_19", "pay_19");
    }

    @Test
    void sendsOrderConfirmationToRegisteredEmailAfterPaymentIsConfirmed() {
        var request = new RazorpayPaymentVerificationRequest("order_21", "pay_21", "signed");
        CustomerOrderResponse order = new CustomerOrderResponse(
                901L, "buyer-1", "farmer-2", 21L, "order_21", "pay_21", OrderStatus.PLACED,
                PaymentStatus.PAID, new BigDecimal("40.00"), "12 Main Road", null, "City", "State",
                "12345", List.of(), LocalDateTime.now());
        when(razorpayGatewayService.verifyPayment("order_21", "pay_21", "signed")).thenReturn(true);
        when(customerOrderService.confirmPayment(21L, "buyer-1", "order_21", "pay_21"))
                .thenReturn(new PaymentConfirmation(true, "Payment verified.", List.of(order), true));
        when(contactDetailsRepository.findById("buyer-1")).thenReturn(java.util.Optional.of(ContactDetails.builder()
                .userId("buyer-1")
                .emailId("buyer@example.com")
                .build()));

        orderPaymentService.verifyPayment("buyer-1", 21L, request);

        verify(emailNotificationService).sendOrderConfirmation("buyer@example.com", order);
    }

    @Test
    void doesNotResendOrderConfirmationForAlreadyConfirmedPayment() {
        var request = new RazorpayPaymentVerificationRequest("order_22", "pay_22", "signed");
        when(razorpayGatewayService.verifyPayment("order_22", "pay_22", "signed")).thenReturn(true);
        when(customerOrderService.confirmPayment(22L, "buyer-1", "order_22", "pay_22"))
                .thenReturn(new PaymentConfirmation(true, "Payment is already confirmed.", List.of()));

        orderPaymentService.verifyPayment("buyer-1", 22L, request);

        verify(emailNotificationService, never()).sendOrderConfirmation(
                org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void signatureFailureDoesNotMarkOrderPaid() {
        var request = new RazorpayPaymentVerificationRequest("order_20", "pay_20", "invalid");
        when(razorpayGatewayService.verifyPayment("order_20", "pay_20", "invalid")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> orderPaymentService.verifyPayment("buyer-1", 20L, request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(customerOrderService, never()).confirmPayment(20L, "buyer-1", "order_20", "pay_20");
        verify(emailNotificationService, never()).sendOrderConfirmation(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any());
    }
}