package com.example.farmersApp.services;

import com.example.farmersApp.dtos.GatewayCreateOrderResponse;
import com.example.farmersApp.dtos.GatewayVerificationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.Map;

@Service
public class RazorpayGatewayService {

    private final RestClient restClient;

    public RazorpayGatewayService(@Value("${razorpay.service.base-url}") String baseUrl) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
    }

    public GatewayCreateOrderResponse createOrder(BigDecimal amountInRupees) {
        try {
            GatewayCreateOrderResponse response = restClient.post()
                    .uri("/api/createOrder")
                    .body(Map.of("amount", amountInRupees))
                    .retrieve()
                    .body(GatewayCreateOrderResponse.class);
            if (response == null || !response.success() || response.order() == null
                    || response.key() == null || response.key().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                        response == null || response.message() == null
                                ? "Razorpay could not create a payment order."
                                : response.message());
            }
            return response;
        } catch (ResponseStatusException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not reach the configured Razorpay payment service.", exception);
        }
    }

    public boolean verifyPayment(String orderId, String paymentId, String signature) {
        try {
            GatewayVerificationResponse response = restClient.post()
                    .uri("/api/verifyPayment")
                    .body(Map.of(
                            "order_id", orderId,
                            "payment_id", paymentId,
                            "signature", signature))
                    .retrieve()
                    .body(GatewayVerificationResponse.class);
            return response != null && response.success();
        } catch (RestClientResponseException exception) {
            if (exception.getStatusCode().is4xxClientError()) {
                return false;
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "The Razorpay service could not verify the payment.", exception);
        } catch (RestClientException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "Could not reach the configured Razorpay payment service.", exception);
        }
    }
}