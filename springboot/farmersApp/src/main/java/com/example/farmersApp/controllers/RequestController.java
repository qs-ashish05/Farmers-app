package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.OtpVerificationRequest;
import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.dtos.RegistrationResponse;
import com.example.farmersApp.dtos.RequestStatusResponse;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.DocumentService;
import com.example.farmersApp.services.OtpService;
import com.example.farmersApp.services.RequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.core.exception.SdkException;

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

    @Autowired
    private DocumentService documentService;

    @PostMapping(value = "/request", consumes = {"multipart/form-data"})
    public ResponseEntity<RegistrationResponse> addRequest(
            @RequestPart("registration") RegistartionRequest registartionRequest,
            @RequestPart(value = "panDocument", required = false) MultipartFile panDocument,
            @RequestPart(value = "bankDocument", required = false) MultipartFile bankDocument) {

        if (registartionRequest.getPhoneNumber() == null || registartionRequest.getPhoneNumber().isEmpty()) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("Phone number is required for OTP verification.")
                            .build(),
                    HttpStatus.BAD_REQUEST
            );
        }

        if (!otpService.isPhoneNumberValidForSms(registartionRequest.getPhoneNumber())) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("Phone number must be in E.164 format when SMS delivery is enabled.")
                            .build(),
                    HttpStatus.BAD_REQUEST
            );
        }

        if (registartionRequest.getPanNumber() == null || registartionRequest.getPanNumber().isBlank()) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("PAN number is required.")
                            .build(),
                    HttpStatus.BAD_REQUEST
            );
        }

        if (requestService.isPanBlocked(registartionRequest.getPanNumber())) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("PAN already exists")
                            .build(),
                    HttpStatus.CONFLICT
            );
        }

        // Save PAN document to MongoDB if provided
        if (panDocument != null && !panDocument.isEmpty()) {
            try {
                String panDocId = documentService.saveDocument(panDocument, "temp", "PAN");
                registartionRequest.setPanDocumentId(panDocId);
            } catch (IllegalArgumentException e) {
                return new ResponseEntity<>(
                        RegistrationResponse.builder()
                                .message("PAN document error: " + e.getMessage())
                                .build(),
                        HttpStatus.BAD_REQUEST
                );
            }
        }

        // Save bank document to MongoDB if provided
        if (bankDocument != null && !bankDocument.isEmpty()) {
            try {
                String bankDocId = documentService.saveDocument(bankDocument, "temp", "BANK");
                registartionRequest.setBankDocumentId(bankDocId);
            } catch (IllegalArgumentException e) {
                return new ResponseEntity<>(
                        RegistrationResponse.builder()
                                .message("Bank document error: " + e.getMessage())
                                .build(),
                        HttpStatus.BAD_REQUEST
                );
            }
        }

        Registration regReq = registartionRequest.to();
        String phoneNumber = registartionRequest.getPhoneNumber();

        Registration savedRegistration = requestService.saveRegistrationWithOtp(regReq, phoneNumber);

        // Update document references in MongoDB with the actual request ID
        if (registartionRequest.getPanDocumentId() != null) {
            documentService.updateDocumentRequestId(registartionRequest.getPanDocumentId(), String.valueOf(savedRegistration.getRequesId()));
        }
        if (registartionRequest.getBankDocumentId() != null) {
            documentService.updateDocumentRequestId(registartionRequest.getBankDocumentId(), String.valueOf(savedRegistration.getRequesId()));
        }

        boolean otpSent;
        try {
            otpSent = otpService.sendOtp(savedRegistration.getRequesId());
        } catch (SdkException e) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .requestId(savedRegistration.getRequesId())
                            .message("Request was saved, but AWS could not accept the OTP SMS. Please contact support.")
                            .build(),
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
        RegistrationResponse response = RegistrationResponse.builder()
                .requestId(savedRegistration.getRequesId())
                .message(otpSent
                        ? "Request submitted successfully. OTP SMS submitted to AWS for delivery."
                        : "Request submitted successfully. OTP was saved in the database; SMS delivery is disabled. Verify using POST /api/v1/verify-otp.")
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

    @GetMapping("/request/pending")
    public ResponseEntity<List<Registration>> getPendingRequests() {
        return new ResponseEntity<>(requestService.getPendingRequests(), HttpStatus.OK);
    }

    @GetMapping("/request/status/{panNumber}")
    public ResponseEntity<RequestStatusResponse> getRequestStatusByPan(@PathVariable String panNumber) {
        return requestService.getLatestRequestByPan(panNumber)
                .map(registration -> new ResponseEntity<>(
                        RequestStatusResponse.builder()
                                .requestId(registration.getRequesId())
                                .panNumber(registration.getPanNumber())
                                .status(registration.getVerificationStatus())
                                .remarks(registration.getRemarks())
                                .message("Request found.")
                                .build(),
                        HttpStatus.OK
                ))
                .orElseGet(() -> new ResponseEntity<>(
                        RequestStatusResponse.builder()
                                .panNumber(RequestService.normalizePan(panNumber))
                                .message("No request found for the given PAN.")
                                .build(),
                        HttpStatus.NOT_FOUND
                ));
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
