package com.example.farmersApp.services;

import com.example.farmersApp.dtos.GatewayCreateOrderResponse;
import com.example.farmersApp.dtos.GatewayOrder;
import com.example.farmersApp.dtos.PaymentConfirmation;
import com.example.farmersApp.dtos.PaymentReservation;
import com.example.farmersApp.dtos.RazorpayPaymentVerificationRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderPaymentServiceTest {

    @Mock
    private CustomerOrderService customerOrderService;

    @Mock
    private RazorpayGatewayService razorpayGatewayService;

    @InjectMocks
    private OrderPaymentService orderPaymentService;

    @Test
    void createsGatewayOrderForServerCalculatedReservationAmount() {
        PaymentReservation reservation = new PaymentReservation(
                17L, new BigDecimal("25.50"), LocalDateTime.now().plusMinutes(10), List.of());
        when(customerOrderService.reserveCheckout("buyer-1")).thenReturn(reservation);
        when(razorpayGatewayService.createOrder(new BigDecimal("25.50"))).thenReturn(
                new GatewayCreateOrderResponse(true, "rzp_test_public", new GatewayOrder("order_17", 2550L, "INR", "created"), null));

        var response = orderPaymentService.startCheckout("buyer-1");

        assertEquals(17L, response.paymentAttemptId());
        assertEquals(2550L, response.amount());
        assertEquals("order_17", response.razorpayOrderId());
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
    void signatureFailureDoesNotMarkOrderPaid() {
        var request = new RazorpayPaymentVerificationRequest("order_20", "pay_20", "invalid");
        when(razorpayGatewayService.verifyPayment("order_20", "pay_20", "invalid")).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> orderPaymentService.verifyPayment("buyer-1", 20L, request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(customerOrderService, never()).confirmPayment(20L, "buyer-1", "order_20", "pay_20");
    }
}