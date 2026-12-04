package com.example.farmersApp.services;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PaymentReservationExpiryJob {

    private final CustomerOrderService customerOrderService;

    public PaymentReservationExpiryJob(CustomerOrderService customerOrderService) {
        this.customerOrderService = customerOrderService;
    }

    @Scheduled(fixedDelayString = "${payments.reservation.expiry-scan-ms:60000}")
    public void expireReservations() {
        customerOrderService.findExpiredPaymentAttemptIds()
                .forEach(customerOrderService::expirePaymentAttempt);
    }
}