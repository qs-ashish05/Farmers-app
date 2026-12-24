package com.example.farmersApp.services;

import com.example.farmersApp.config.NotificationClientConfig;
import com.example.farmersApp.dtos.CustomerOrderResponse;
import com.example.farmersApp.enums.OrderStatus;
import com.example.farmersApp.enums.PaymentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class EmailNotificationServiceTest {

    @Test
    void registersRestClientBuilderBean() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext(
                NotificationClientConfig.class)) {
            assertNotNull(context.getBean(RestClient.Builder.class));
        }
    }

    @Test
    void sendsFarmerOtpUsingNotificationApiContract() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", MediaType.APPLICATION_JSON_VALUE))
                .andExpect(content().json("""
                        {
                          "subject": "Verification code for the Farmer registration",
                          "email_line_1": "please verify your email id using otp within 1 minute",
                          "email_line_2": "5832",
                          "receivers_email": "farmer@example.com",
                          "type": "otp",
                          "optional": {}
                        }
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":true,\"message\":\"Submission saved\"}"));

        assertTrue(service.sendFarmerOtp("farmer@example.com", "5832"));
        server.verify();
    }

    @Test
    void sendsUserOtpToRegisteredEmail() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "subject": "Verification code for your account registration",
                          "email_line_1": "Please verify your email address using this OTP within 1 minute.",
                          "email_line_2": "6941",
                          "receivers_email": "buyer@example.com",
                          "type": "otp",
                          "optional": {}
                        }
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":true,\"message\":\"Submission saved\"}"));

        assertTrue(service.sendUserOtp("buyer@example.com", "6941"));
        server.verify();
    }

    @Test
    void sendsFarmerApprovalWithGeneratedCredentials() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", MediaType.APPLICATION_JSON_VALUE))
                .andExpect(content().json("""
                        {
                          "subject": "Farmer registration approved",
                          "email_line_1": "Your request for registration as a farmer is approved.",
                          "email_line_2": "Please note your initial credentials as user id - farmer@example.com, password - TempPass123",
                          "receivers_email": "farmer@example.com",
                          "type": "registration_approved",
                          "optional": {}
                        }
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":true,\"message\":\"Submission saved\"}"));

        assertTrue(service.sendFarmerApproval("farmer@example.com", "farmer@example.com", "TempPass123"));
        server.verify();
    }

    @Test
    void sendsUserSignupCredentialsToTheNewUsersEmail() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "subject": "Your account has been created",
                          "email_line_1": "Your user account has been created successfully.",
                          "email_line_2": "Your user ID is buyer@example.com and your initial password is Random@123. Please change your password after your first login.",
                          "receivers_email": "buyer@example.com",
                          "type": "registration_credentials",
                          "optional": {}
                        }
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":true,\"message\":\"Submission saved\"}"));

        assertTrue(service.sendUserCredentials("buyer@example.com", "buyer@example.com", "Random@123"));
        server.verify();
    }

    @Test
    void sendsFarmerRejectionWithAdminRemarks() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "subject": "Farmer registration request rejected",
                          "email_line_1": "Your request for registration as a farmer has been rejected.",
                          "email_line_2": "Reason: Incomplete documents",
                          "receivers_email": "farmer@example.com",
                          "type": "registration_rejected",
                          "optional": {}
                        }
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":true,\"message\":\"Submission saved\"}"));

        assertTrue(service.sendFarmerRejection("farmer@example.com", "Incomplete documents"));
        server.verify();
    }

    @Test
    void sendsOrderConfirmationWithOrderDetails() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        CustomerOrderResponse order = new CustomerOrderResponse(
                901L, "buyer-1", "farmer-2", 45L, "order_45", "pay_45", OrderStatus.PLACED,
                PaymentStatus.PAID, new BigDecimal("40.00"), "12 Main Road", null, "City", "State",
                "12345", List.of(), LocalDateTime.now());
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "subject": "Order confirmation - 901",
                          "email_line_1": "Hey, your order with ID 901 has been confirmed after successful payment.",
                          "email_line_2": "We received your payment of INR 40.00. The seller will process your order soon.",
                          "receivers_email": "buyer@example.com",
                          "type": "order",
                          "optional": {"orderId": 901}
                        }
                        """))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":true}"));

        assertTrue(service.sendOrderConfirmation("buyer@example.com", order));
        server.verify();
    }

    @Test
    void reportsRejectedNotificationWithoutRetrying() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        EmailNotificationService service = new EmailNotificationService("https://notify.test", builder);
        server.expect(requestTo("https://notify.test/api/notifications"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertFalse(service.sendFarmerOtp("farmer@example.com", "5832"));
        server.verify();
    }
}