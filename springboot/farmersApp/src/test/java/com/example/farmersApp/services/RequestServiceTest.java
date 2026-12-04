package com.example.farmersApp.services;

import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RequestServiceTest {

    @Mock
    private RequestRepository requestRepository;

    @Mock
    private OtpService otpService;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private MasterProvisioningService masterProvisioningService;

    @InjectMocks
    private RequestService requestService;

    @Test
    void savesRegistrationEmailWithOtp() {
        Registration registration = Registration.builder()
                .requesId(14L)
                .emailId("buyer@example.com")
                .build();
        when(requestRepository.save(registration)).thenReturn(registration);
        when(otpService.generateOtp()).thenReturn("1234");

        requestService.saveRegistrationWithOtp(registration, "+15551234567");

        verify(otpService).saveOtp(14L, "buyer@example.com", "+15551234567", "1234");
    }

    @Test
    void automaticallyApprovesUserRegistrationAfterOtpVerification() {
        Registration registration = Registration.builder()
                .requesId(15L)
                .role("USER")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(requestRepository.findById(15L)).thenReturn(Optional.of(registration));
        when(requestRepository.save(registration)).thenReturn(registration);

        Registration processed = requestService.processVerifiedRequest(15L);

        assertEquals(VerificationStatus.APPROVED, processed.getVerificationStatus());
    }

    @Test
    void leavesFarmerRegistrationAwaitingAdminApprovalAfterOtpVerification() {
        Registration registration = Registration.builder()
                .requesId(16L)
                .role("FARMER")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(requestRepository.findById(16L)).thenReturn(Optional.of(registration));
        when(requestRepository.save(registration)).thenReturn(registration);

        Registration processed = requestService.processVerifiedRequest(16L);

        assertEquals(VerificationStatus.VERIFIED, processed.getVerificationStatus());
    }
}