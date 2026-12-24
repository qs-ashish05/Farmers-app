package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.OtpVerificationRequest;
import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.dtos.RegistrationResponse;
import com.example.farmersApp.dtos.RequestStatusResponse;
import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.DocumentService;
import com.example.farmersApp.services.EmailNotificationService;
import com.example.farmersApp.services.MasterProvisioningService;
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
import java.util.logging.Level;
import java.util.logging.Logger;

@RestController
@RequestMapping("/api/v1")
public class RequestController {

    private static final Logger LOGGER = Logger.getLogger(RequestController.class.getName());

    @Autowired
    private RequestService requestService;

    @Autowired
    private OtpService otpService;

    @Autowired
    private DocumentService documentService;

    @Autowired
    private MasterProvisioningService masterProvisioningService;

    @Autowired
    private EmailNotificationService emailNotificationService;

    @PostMapping(value = "/request", consumes = {"multipart/form-data"})
    public ResponseEntity<RegistrationResponse> addRequest(
            @RequestPart("registration") RegistartionRequest registartionRequest,
            @RequestPart(value = "panDocument", required = false) MultipartFile panDocument,
            @RequestPart(value = "bankDocument", required = false) MultipartFile bankDocument) {

        boolean userRole = "USER".equalsIgnoreCase(registartionRequest.getRole() == null
                ? "" : registartionRequest.getRole().trim());

        if (userRole) {
            String fullName = registartionRequest.getFullName();
            if (fullName == null || fullName.isBlank()) {
                fullName = String.join(" ", List.of(
                        registartionRequest.getFirstName() == null ? "" : registartionRequest.getFirstName().trim(),
                        registartionRequest.getLastName() == null ? "" : registartionRequest.getLastName().trim()
                )).trim();
            }
            if (fullName.isBlank()) {
                return badRequest("Full name is required for User registration.");
            }
            registartionRequest.setFullName(fullName.trim());

            String emailId = registartionRequest.getEmailId();
            if (emailId == null || !emailId.trim().matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                return badRequest("A valid email is required for User registration.");
            }
            registartionRequest.setEmailId(emailId.trim().toLowerCase(java.util.Locale.ROOT));

            if (isBlank(registartionRequest.getAdrcLine1())
                    || isBlank(registartionRequest.getState())
                    || isBlank(registartionRequest.getCity())
                    || isBlank(registartionRequest.getPincode())) {
                return badRequest("Address Line 1, State, City, and Pincode are required for User registration.");
            }
        }

        boolean emailInUse = userRole
                ? requestService.isUserEmailInUse(registartionRequest.getEmailId())
                : requestService.isFarmerEmailInUse(registartionRequest.getEmailId());
        if (!isBlank(registartionRequest.getEmailId()) && emailInUse) {
            return new ResponseEntity<>(RegistrationResponse.builder()
                    .message("An active account or OTP-verified registration already exists for this email.")
                    .build(), HttpStatus.CONFLICT);
        }

        if (isBlank(registartionRequest.getPhoneNumber())) {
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

        if (!userRole && (registartionRequest.getPanNumber() == null || registartionRequest.getPanNumber().isBlank())) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("PAN number is required.")
                            .build(),
                    HttpStatus.BAD_REQUEST
            );
        }

        if (!userRole && requestService.isPanBlocked(registartionRequest.getPanNumber())) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .message("PAN already exists")
                            .build(),
                    HttpStatus.CONFLICT
            );
        }

        // Save PAN document to MongoDB if provided
        if (!userRole && panDocument != null && !panDocument.isEmpty()) {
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
        if (userRole) {
            regReq.setPanNumber(null);
        }

        String phoneNumber = registartionRequest.getPhoneNumber();
        Registration savedRegistration;
        try {
            savedRegistration = requestService.saveRegistrationWithOtp(regReq, phoneNumber);
        } catch (IllegalStateException exception) {
            return new ResponseEntity<>(RegistrationResponse.builder()
                    .message(exception.getMessage())
                    .build(), HttpStatus.CONFLICT);
        }

        // Update document references in MongoDB with the actual request ID
        if (registartionRequest.getPanDocumentId() != null) {
            documentService.updateDocumentRequestId(registartionRequest.getPanDocumentId(), String.valueOf(savedRegistration.getRequesId()));
        }
        if (registartionRequest.getBankDocumentId() != null) {
            documentService.updateDocumentRequestId(registartionRequest.getBankDocumentId(), String.valueOf(savedRegistration.getRequesId()));
        }

        boolean otpEmailSent = userRole
                ? otpService.sendUserOtpEmail(savedRegistration.getRequesId())
                : otpService.sendOtpEmail(savedRegistration.getRequesId());
        boolean otpSent;
        try {
            otpSent = otpService.sendOtp(savedRegistration.getRequesId());
        } catch (SdkException e) {
            return new ResponseEntity<>(
                    RegistrationResponse.builder()
                            .requestId(savedRegistration.getRequesId())
                            .message(userRole
                                    ? "Signup was saved, but AWS could not accept the OTP SMS. "
                                    + (otpEmailSent
                                    ? "The OTP email was submitted for delivery. "
                                    : "OTP email delivery was not confirmed. ")
                                    + "Account credentials will be created and emailed only after successful OTP verification."
                                    : otpEmailSent
                                    ? "Request was saved and the OTP email was accepted, but AWS could not accept the OTP SMS."
                                    : "Request was saved, but neither the OTP email nor the AWS SMS delivery was confirmed. Do not retry signup.")
                            .build(),
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }
        RegistrationResponse response = RegistrationResponse.builder()
                .requestId(savedRegistration.getRequesId())
                .message(userRole
                        ? (otpSent
                        ? "Signup submitted. OTP SMS submitted to AWS for delivery. "
                        + (otpEmailSent ? "OTP email was sent. " : "OTP email delivery was not confirmed. ")
                        + "Account credentials will be created and emailed only after successful OTP verification."
                        : otpEmailSent
                        ? "Signup submitted. OTP email was sent; SMS delivery is disabled. Verify using POST /api/v1/verify-otp. "
                        + "Account credentials will be created and emailed only after successful OTP verification."
                        : "Signup was saved, but OTP email delivery was not confirmed and SMS delivery is disabled. "
                        + "Please contact support to resend the OTP.")
                        : otpSent && otpEmailSent
                        ? "Request submitted successfully. OTP email and SMS were submitted for delivery."
                        : otpSent
                        ? "Request submitted successfully. OTP SMS was submitted, but the email service did not confirm delivery. Do not retry signup."
                        : otpEmailSent
                        ? "Request submitted successfully. OTP email was sent; SMS delivery is disabled. Verify using POST /api/v1/verify-otp."
                        : "Request was saved, but OTP email delivery was not confirmed and SMS delivery is disabled. Do not retry signup.")
                .build();

        return new ResponseEntity<>(response, HttpStatus.CREATED);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private ResponseEntity<RegistrationResponse> badRequest(String message) {
        return new ResponseEntity<>(RegistrationResponse.builder().message(message).build(), HttpStatus.BAD_REQUEST);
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

            if (result.getMessage().contains("exceeded")) {
                requestService.markRequestAsFailed(verificationRequest.getRequestId());
            } else if (result.getMessage().contains("expired")) {
                Registration registration = requestService.getRegistrationById(verificationRequest.getRequestId());
                if (!"FARMER".equalsIgnoreCase(registration.getRole())) {
                    requestService.markRequestAsFailed(verificationRequest.getRequestId());
                }
            }

            return new ResponseEntity<>(response, HttpStatus.UNAUTHORIZED);
        }

        Registration registration = requestService.getRegistrationById(verificationRequest.getRequestId());
        MasterProvisioningService.ProvisionResult userCredentials = null;
        if ("USER".equalsIgnoreCase(registration.getRole())) {
            userCredentials = masterProvisioningService.provisionApprovedUser(registration);
        }
        Registration processedRegistration = requestService.processVerifiedRequest(verificationRequest.getRequestId());

        boolean credentialsEmailSent = false;
        if (userCredentials != null) {
            try {
                credentialsEmailSent = emailNotificationService.sendUserCredentials(
                        processedRegistration.getEmailId(), userCredentials.userId(), userCredentials.plainPassword());
            } catch (RuntimeException e) {
                LOGGER.log(Level.WARNING, "User account was created, but the credentials email could not be prepared.", e);
            }
        }

        response.put("success", true);
        response.put("message", "USER".equalsIgnoreCase(processedRegistration.getRole())
                ? "OTP verified successfully. User account is active and does not require admin approval. "
                + (credentialsEmailSent
                ? "Account credentials were submitted to the registered email."
                : "Credentials email delivery was not confirmed; please contact support.")
                : "OTP verified successfully. Request has been processed.");
        response.put("registration", processedRegistration);
        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @PostMapping("/request/{requestId}/regenerate-otp")
    public ResponseEntity<Map<String, Object>> regenerateFarmerOtp(@PathVariable Long requestId) {
        Map<String, Object> response = new HashMap<>();
        Registration registration = requestService.findRegistrationById(requestId).orElse(null);
        if (registration == null) {
            response.put("success", false);
            response.put("message", "Registration request not found.");
            return new ResponseEntity<>(response, HttpStatus.NOT_FOUND);
        }
        if (!"FARMER".equalsIgnoreCase(registration.getRole())
                || registration.getVerificationStatus() != VerificationStatus.PENDING) {
            response.put("success", false);
            response.put("message", "OTP can only be regenerated for a pending farmer registration.");
            return new ResponseEntity<>(response, HttpStatus.CONFLICT);
        }

        try {
            otpService.regenerateOtp(requestId);
        } catch (IllegalStateException exception) {
            response.put("success", false);
            response.put("message", exception.getMessage());
            return new ResponseEntity<>(response, HttpStatus.CONFLICT);
        }

        boolean otpEmailSent = otpService.sendOtpEmail(requestId);
        boolean otpSmsSent = false;
        try {
            otpSmsSent = otpService.sendOtp(requestId);
        } catch (SdkException exception) {
            LOGGER.log(Level.WARNING, "A regenerated farmer OTP was saved, but AWS could not accept the SMS.", exception);
        }

        response.put("success", true);
        response.put("message", otpEmailSent && otpSmsSent
                ? "A new OTP was sent by email and submitted to SMS. It expires in 1 minute."
                : otpEmailSent
                ? "A new OTP was emailed. SMS delivery is disabled or was not confirmed. It expires in 1 minute."
                : otpSmsSent
                ? "A new OTP was submitted to SMS, but email delivery was not confirmed. It expires in 1 minute."
                : "A new OTP was generated, but delivery was not confirmed. It expires in 1 minute.");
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
