package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.dtos.RegistrationResponse;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.DocumentService;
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
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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

    private RequestController requestController;

    @BeforeEach
    void setUp() {
        requestController = new RequestController();
        ReflectionTestUtils.setField(requestController, "requestService", requestService);
        ReflectionTestUtils.setField(requestController, "otpService", otpService);
        ReflectionTestUtils.setField(requestController, "documentService", documentService);
        ReflectionTestUtils.setField(requestController, "masterProvisioningService", masterProvisioningService);
    }

    @Test
    void userSignupReservesEmailCredentialsAndPersistsRequestedDetails() {
        String email = "buyer@example.com";
        String phone = "+15551234567";
        when(requestService.isUserEmailInUse(email)).thenReturn(false);
        when(otpService.isPhoneNumberValidForSms(phone)).thenReturn(true);
        when(masterProvisioningService.reserveUserCredentials(any(Registration.class)))
                .thenReturn(new MasterProvisioningService.ProvisionResult(email, "Random@123"));
        when(requestService.saveRegistrationWithOtp(any(Registration.class), eq(phone)))
                .thenReturn(Registration.builder().requesId(88L).build());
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
        assertEquals(email, body.getUserId());
        assertEquals("Random@123", body.getTemporaryPassword());
        assertTrue(body.getMessage().contains("admin approval is not required"));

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
        verify(masterProvisioningService).reserveUserCredentials(any(Registration.class));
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