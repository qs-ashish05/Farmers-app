package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.OtpVerificationRequest;
import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.dtos.RegistrationResponse;
import com.example.farmersApp.enums.OtpStatus;
import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.DocumentService;
import com.example.farmersApp.services.EmailNotificationService;
import com.example.farmersApp.services.MasterProvisioningService;
import com.example.farmersApp.services.OtpService;
import com.example.farmersApp.services.RequestService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestControllerTest {

    @Mock
    private RequestService requestService;

    @Mock
    private OtpService otpService;

    @Mock
    private DocumentService documentService;

    @Mock
    private MasterProvisioningService masterProvisioningService;

    @Mock
    private EmailNotificationService emailNotificationService;

    private RequestController requestController;

    @BeforeEach
    void setUp() {
        requestController = new RequestController();
        ReflectionTestUtils.setField(requestController, "requestService", requestService);
        ReflectionTestUtils.setField(requestController, "otpService", otpService);
        ReflectionTestUtils.setField(requestController, "documentService", documentService);
        ReflectionTestUtils.setField(requestController, "masterProvisioningService", masterProvisioningService);
        ReflectionTestUtils.setField(requestController, "emailNotificationService", emailNotificationService);
    }

    @Test
    void userSignupSendsOtpButDoesNotCreateOrSendCredentials() {
        String email = "buyer@example.com";
        String phone = "+15551234567";
        when(requestService.isUserEmailInUse(email)).thenReturn(false);
        when(otpService.isPhoneNumberValidForSms(phone)).thenReturn(true);
        when(requestService.saveRegistrationWithOtp(any(Registration.class), eq(phone)))
                .thenReturn(Registration.builder().requesId(88L).emailId(email).build());
        when(otpService.sendUserOtpEmail(88L)).thenReturn(true);
        when(otpService.sendOtp(88L)).thenReturn(false);

        RegistartionRequest request = RegistartionRequest.builder()
                .role("User")
                .fullName("Buyer Name")
                .phoneNumber(phone)
                .emailId("Buyer@Example.com")
                .adrcLine1("12 Main Road")
                .adrcLine2("Apartment 4")
                .state("State")
                .city("City")
                .pincode("12345")
                .build();

        var response = requestController.addRequest(request, null, null);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        RegistrationResponse body = response.getBody();
        assertNull(body.getUserId());
        assertNull(body.getTemporaryPassword());
        assertTrue(body.getMessage().contains("OTP email"));

        ArgumentCaptor<Registration> registrationCaptor = ArgumentCaptor.forClass(Registration.class);
        verify(requestService).saveRegistrationWithOtp(registrationCaptor.capture(), eq(phone));
        Registration savedRegistration = registrationCaptor.getValue();
        assertEquals("Buyer Name", savedRegistration.getFullName());
        assertEquals(email, savedRegistration.getEmailId());
        assertEquals("12 Main Road", savedRegistration.getAdrcLine1());
        assertEquals("Apartment 4", savedRegistration.getAdrcLine2());
        assertEquals("State", savedRegistration.getState());
        assertEquals("City", savedRegistration.getCity());
        assertEquals("12345", savedRegistration.getPincode());
        assertNull(savedRegistration.getPanNumber());
        verify(masterProvisioningService, never()).reserveUserCredentials(any(Registration.class));
        verify(emailNotificationService, never()).sendUserCredentials(any(), any(), any());
        verify(otpService).sendUserOtpEmail(88L);
    }

    @Test
    void farmerSignupRejectsEmailAlreadyUsedByVerifiedAccount() {
        String email = "farmer@example.com";
        String phone = "+15551234567";
        when(requestService.isFarmerEmailInUse(email)).thenReturn(true);

        RegistartionRequest request = RegistartionRequest.builder()
                .role("FARMER")
                .firstName("Farmer")
                .LastName("Name")
                .phoneNumber(phone)
                .emailId(email)
                .panNumber("ABCDE1234F")
                .build();

        ResponseEntity<RegistrationResponse> response = requestController.addRequest(request, null, null);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        verify(requestService, never()).saveRegistrationWithOtp(any(Registration.class), eq(phone));
    }

    @Test
    void successfulUserOtpVerificationCreatesAccountAndEmailsCredentials() {
        Registration registration = Registration.builder()
                .requesId(90L)
                .role("USER")
                .emailId("buyer@example.com")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        Registration approvedRegistration = Registration.builder()
                .requesId(90L)
                .role("USER")
                .emailId("buyer@example.com")
                .verificationStatus(VerificationStatus.APPROVED)
                .build();
        when(otpService.verifyOtp(90L, "5832"))
                .thenReturn(new OtpService.OtpVerificationResult(true, "OTP verified successfully."));
        when(requestService.getRegistrationById(90L)).thenReturn(registration);
        when(masterProvisioningService.provisionApprovedUser(registration))
                .thenReturn(new MasterProvisioningService.ProvisionResult("buyer@example.com", "Random@123"));
        when(requestService.processVerifiedRequest(90L)).thenReturn(approvedRegistration);
        when(emailNotificationService.sendUserCredentials("buyer@example.com", "buyer@example.com", "Random@123"))
                .thenReturn(true);

        ResponseEntity<Map<String, Object>> response = requestController.verifyOtp(
                OtpVerificationRequest.builder().requestId(90L).otp("5832").build());

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().get("message").toString().contains("credentials were submitted"));
        assertNull(response.getBody().get("password"));
        var inOrder = inOrder(masterProvisioningService, requestService, emailNotificationService);
        inOrder.verify(masterProvisioningService).provisionApprovedUser(registration);
        inOrder.verify(requestService).processVerifiedRequest(90L);
        inOrder.verify(emailNotificationService)
                .sendUserCredentials("buyer@example.com", "buyer@example.com", "Random@123");
    }

    @Test
    void incorrectUserOtpDoesNotCreateOrEmailCredentials() {
        when(otpService.verifyOtp(91L, "wrong"))
                .thenReturn(new OtpService.OtpVerificationResult(false, "Invalid OTP. 4 attempts remaining."));

        ResponseEntity<Map<String, Object>> response = requestController.verifyOtp(
                OtpVerificationRequest.builder().requestId(91L).otp("wrong").build());

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("Invalid OTP. 4 attempts remaining.", response.getBody().get("message"));
        verify(masterProvisioningService, never()).provisionApprovedUser(any());
        verify(requestService, never()).processVerifiedRequest(91L);
        verify(emailNotificationService, never()).sendUserCredentials(any(), any(), any());
    }

    @Test
    void farmerCanRegenerateOtpAfterItExpires() {
        Registration registration = Registration.builder()
                .requesId(92L)
                .role("FARMER")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(requestService.findRegistrationById(92L)).thenReturn(Optional.of(registration));
        when(otpService.regenerateOtp(92L)).thenReturn(com.example.farmersApp.models.Otp.builder()
                .requestId(92L)
                .status(OtpStatus.PENDING)
                .build());
        when(otpService.sendOtpEmail(92L)).thenReturn(true);
        when(otpService.sendOtp(92L)).thenReturn(false);

        ResponseEntity<Map<String, Object>> response = requestController.regenerateFarmerOtp(92L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().get("message").toString().contains("expires in 1 minute"));
        verify(otpService).regenerateOtp(92L);
        verify(otpService).sendOtpEmail(92L);
        verify(otpService).sendOtp(92L);
    }

    @Test
    void nonFarmerCannotRegenerateOtp() {
        Registration registration = Registration.builder()
                .requesId(93L)
                .role("USER")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(requestService.findRegistrationById(93L)).thenReturn(Optional.of(registration));

        ResponseEntity<Map<String, Object>> response = requestController.regenerateFarmerOtp(93L);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        verify(otpService, never()).regenerateOtp(93L);
    }

    @Test
    void expiredFarmerOtpDoesNotCloseRegistrationBeforeRegeneration() {
        Registration registration = Registration.builder()
                .requesId(94L)
                .role("FARMER")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(otpService.verifyOtp(94L, "5832"))
                .thenReturn(new OtpService.OtpVerificationResult(false, "OTP has expired. Please request a new OTP."));
        when(requestService.getRegistrationById(94L)).thenReturn(registration);

        ResponseEntity<Map<String, Object>> response = requestController.verifyOtp(
                OtpVerificationRequest.builder().requestId(94L).otp("5832").build());

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        verify(requestService, never()).markRequestAsFailed(94L);
    }

    @Test
    void farmerRegistrationSendsOtpEmail() {
        String phone = "+15551234567";
        when(otpService.isPhoneNumberValidForSms(phone)).thenReturn(true);
        when(requestService.isPanBlocked("ABCDE1234F")).thenReturn(false);
        when(requestService.saveRegistrationWithOtp(any(Registration.class), eq(phone)))
                .thenReturn(Registration.builder().requesId(89L).emailId("farmer@example.com").build());
        when(otpService.sendOtpEmail(89L)).thenReturn(true);
        when(otpService.sendOtp(89L)).thenReturn(false);

        RegistartionRequest request = RegistartionRequest.builder()
                .role("FARMER")
                .firstName("Farm")
                .phoneNumber(phone)
                .emailId("farmer@example.com")
                .panNumber("ABCDE1234F")
                .build();

        var response = requestController.addRequest(request, null, null);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertTrue(response.getBody().getMessage().contains("OTP email was sent"));
        verify(otpService).sendOtpEmail(89L);
        verify(emailNotificationService, never()).sendUserCredentials(any(), any(), any());
    }

    @Test
    void userSignupRequiresStructuredAddress() {
        RegistartionRequest request = RegistartionRequest.builder()
                .role("USER")
                .fullName("Buyer Name")
                .phoneNumber("+15551234567")
                .emailId("buyer@example.com")
                .build();

        var response = requestController.addRequest(request, null, null);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verify(requestService, org.mockito.Mockito.never()).saveRegistrationWithOtp(any(), any());
    }
}