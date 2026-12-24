package com.example.farmersApp.services;

import com.example.farmersApp.dtos.CustomerOrderResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class EmailNotificationService {

    private static final Logger LOGGER = Logger.getLogger(EmailNotificationService.class.getName());

    private final RestClient restClient;

    public EmailNotificationService(
            @Value("${notification.api.base-url:https://qs-notify.vercel.app}") String baseUrl,
            RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.clone().baseUrl(baseUrl).build();
    }

    public boolean sendFarmerOtp(String email, String otp) {
        return submit(Map.of(
                "subject", "Verification code for the Farmer registration",
                "email_line_1", "please verify your email id using otp within 1 minute",
                "email_line_2", otp,
                "receivers_email", email,
                "type", "otp",
                "optional", Map.of()));
    }

    public boolean sendUserOtp(String email, String otp) {
        return submit(Map.of(
                "subject", "Verification code for your account registration",
                "email_line_1", "Please verify your email address using this OTP within 1 minute.",
                "email_line_2", otp,
                "receivers_email", email,
                "type", "otp",
                "optional", Map.of()));
    }

    public boolean sendFarmerApproval(String email, String userId, String password) {
        if (email == null || email.isBlank()) {
            LOGGER.warning("Farmer approval email was not sent because the registration email is missing.");
            return false;
        }
        return submit(Map.of(
                "subject", "Farmer registration approved",
                "email_line_1", "Your request for registration as a farmer is approved.",
                "email_line_2", "Please note your initial credentials as user id - " + userId
                        + ", password - " + password,
                "receivers_email", email,
                "type", "registration_approved",
                "optional", Map.of()));
    }

    public boolean sendUserCredentials(String email, String userId, String password) {
        if (email == null || email.isBlank() || userId == null || password == null) {
            LOGGER.warning("User credentials email was not sent because required signup details are missing.");
            return false;
        }
        return submit(Map.of(
                "subject", "Your account has been created",
                "email_line_1", "Your user account has been created successfully.",
                "email_line_2", "Your user ID is " + userId + " and your initial password is " + password
                        + ". Please change your password after your first login.",
                "receivers_email", email,
                "type", "registration_credentials",
                "optional", Map.of()));
    }

    public boolean sendFarmerRejection(String email, String remarks) {
        if (email == null || email.isBlank()) {
            LOGGER.warning("Farmer rejection email was not sent because the registration email is missing.");
            return false;
        }
        String details = remarks == null || remarks.isBlank()
                ? "Please contact the administrator for more information."
                : "Reason: " + remarks;
        return submit(Map.of(
                "subject", "Farmer registration request rejected",
                "email_line_1", "Your request for registration as a farmer has been rejected.",
                "email_line_2", details,
                "receivers_email", email,
                "type", "registration_rejected",
                "optional", Map.of()));
    }

    public boolean sendOrderConfirmation(String email, CustomerOrderResponse order) {
        return submit(Map.of(
                "subject", "Order confirmation - " + order.orderId(),
                "email_line_1", "Hey, your order with ID " + order.orderId()
                        + " has been confirmed after successful payment.",
                "email_line_2", "We received your payment of INR " + order.totalAmount().toPlainString()
                        + ". The seller will process your order soon.",
                "receivers_email", email,
                "type", "order",
                "optional", Map.of("orderId", order.orderId())));
    }

    private boolean submit(Map<String, Object> request) {
        try {
            ResponseEntity<NotificationApiResponse> response = restClient.post()
                    .uri("/api/notifications")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toEntity(NotificationApiResponse.class);
            if (response.getStatusCode().value() == 201
                    && response.getBody() != null
                    && response.getBody().ok()) {
                return true;
            }
            LOGGER.warning("Notification API did not accept the email; the request was not retried.");
            return false;
        } catch (RestClientException exception) {
            LOGGER.log(Level.WARNING, "Notification API call failed; the request was not retried.", exception);
            return false;
        }
    }

    private record NotificationApiResponse(boolean ok) {
    }
}