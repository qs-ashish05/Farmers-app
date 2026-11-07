package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.OtpVerificationRequest;
import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.dtos.RegistrationResponse;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.OtpService;
import com.example.farmersApp.services.RequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class RequestController {

    @Autowired
    private RequestService requestService;

    @Autowired
    private OtpService otpService;

    @PostMapping("/request")
    public ResponseEntity<RegistrationResponse> addRequest(@RequestBody RegistartionRequest registartionRequest) {
        if (registartionRequest.getPhoneNumber() == null || registartionRequest.getPhoneNumber().isEmpty()) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("Phone number is required for OTP verification.")
                            .build(),
                    HttpStatus.BAD_REQUEST
            );
        }

        Registration regReq = registartionRequest.to();
        String phoneNumber = registartionRequest.getPhoneNumber();

        Registration savedRegistration = requestService.saveRegistrationWithOtp(regReq, phoneNumber);

        RegistrationResponse response = RegistrationResponse.builder()
                .requestId(savedRegistration.getRequesId())
                .message("Request submitted successfully. OTP verification is pending. Please check the database for the generated OTP and verify using POST /api/v1/verify-otp.")
                .build();

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<Map<String, Object>> verifyOtp(@RequestBody OtpVerificationRequest verificationRequest) {
        Map<String, Object> response = new HashMap<>();

        if (verificationRequest.getRequestId() == null || verificationRequest.getOtp() == null || verificationRequest.getOtp().isEmpty()) {
            response.put("success", false);
            response.put("message", "Request ID and OTP are required.");
            return new ResponseEntity<>(response, HttpStatus.BAD_REQUEST);
        }

        OtpService.OtpVerificationResult result = otpService.verifyOtp(verificationRequest.getRequestId(), verificationRequest.getOtp());

        if (!result.isSuccess()) {
            response.put("success", false);
            response.put("message", result.getMessage());

            // Check if OTP is expired or max attempts exceeded
            if (result.getMessage().contains("expired") || result.getMessage().contains("exceeded")) {
                requestService.markRequestAsFailed(verificationRequest.getRequestId());
            }

            return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
        }

        Registration processedRegistration = requestService.processVerifiedRequest(verificationRequest.getRequestId());

        response.put("success", true);
        response.put("message", "OTP verified successfully. Request has been processed.");
        response.put("registration", processedRegistration);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @GetMapping("/request/{id}")
    public ResponseEntity<Registration> getRequestById(@PathVariable Long id) {
        Registration registration = requestService.getRegistrationById(id);
        return new ResponseEntity<>(registration, HttpStatus.OK);
    }

    @GetMapping("/request")
    public ResponseEntity<List<Registration>> getAllRequests() {
        List<Registration> registrations = requestService.getAllRegistrations();
        return new ResponseEntity<>(registrations, HttpStatus.OK);
    }

    @DeleteMapping("/request/{id}")
    public ResponseEntity<Void> deleteRequest(@PathVariable Long id) {
        requestService.deleteRegistration(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
