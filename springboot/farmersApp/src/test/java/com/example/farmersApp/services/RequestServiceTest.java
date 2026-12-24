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

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.inOrder;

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

    @Mock
    private DocumentService documentService;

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
    void allowsEmailReuseWhenPreviousOtpWasNotVerified() {
        Registration previousRequest = Registration.builder()
                .requesId(19L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(masterProvisioningService.isEmailInUse("farmer@example.com")).thenReturn(false);
        when(requestRepository.findByEmailIdIgnoreCase("farmer@example.com"))
                .thenReturn(List.of(previousRequest));
        when(otpService.isVerified(19L)).thenReturn(false);

        assertFalse(requestService.isFarmerEmailInUse("farmer@example.com"));
    }

    @Test
    void allowsEmailReuseAfterRejectedRequestEvenIfItsOtpWasVerified() {
        Registration rejectedRequest = Registration.builder()
                .requesId(20L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.REJECTED)
                .build();
        when(masterProvisioningService.isEmailInUse("farmer@example.com")).thenReturn(false);
        when(requestRepository.findByEmailIdIgnoreCase("farmer@example.com"))
                .thenReturn(List.of(rejectedRequest));

        assertFalse(requestService.isFarmerEmailInUse("farmer@example.com"));
    }

    @Test
    void verifiedRegistrationStillReservesEmail() {
        Registration verifiedRequest = Registration.builder()
                .requesId(21L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        when(masterProvisioningService.isEmailInUse("farmer@example.com")).thenReturn(false);
        when(requestRepository.findByEmailIdIgnoreCase("farmer@example.com"))
                .thenReturn(List.of(verifiedRequest));

        assertTrue(requestService.isFarmerEmailInUse("farmer@example.com"));
    }

    @Test
    void farmerSignupDoesNotReplacePendingUserRegistration() {
        Registration pendingUserRequest = Registration.builder()
                .requesId(24L)
                .role("USER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        when(masterProvisioningService.isEmailInUse("farmer@example.com")).thenReturn(false);
        when(requestRepository.findByEmailIdIgnoreCase("farmer@example.com"))
                .thenReturn(List.of(pendingUserRequest));

        assertTrue(requestService.isFarmerEmailInUse("farmer@example.com"));
    }

    @Test
    void replacesUnverifiedRegistrationAndItsOtpAndDocumentsOnNewSignup() {
        Registration previousRequest = Registration.builder()
                .requesId(22L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.PENDING)
                .build();
        Registration newRequest = Registration.builder()
                .requesId(23L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .build();
        when(masterProvisioningService.isEmailInUse("farmer@example.com")).thenReturn(false);
        when(requestRepository.findByEmailIdIgnoreCase("farmer@example.com"))
                .thenReturn(List.of(previousRequest));
        when(otpService.isVerified(22L)).thenReturn(false);
        when(requestRepository.save(newRequest)).thenReturn(newRequest);
        when(otpService.generateOtp()).thenReturn("1234");

        Registration saved = requestService.saveRegistrationWithOtp(newRequest, "+15551234567");

        assertEquals(23L, saved.getRequesId());
        verify(otpService).deleteOtp(22L);
        verify(documentService).deleteDocumentsByRequestId("22");
        verify(otpService).saveOtp(23L, "farmer@example.com", "+15551234567", "1234");
        var order = inOrder(requestRepository);
        order.verify(requestRepository).delete(previousRequest);
        order.verify(requestRepository).flush();
        order.verify(requestRepository).save(newRequest);
    }

    @Test
    void expiredUnverifiedFarmerRequestDoesNotBlockPanReuse() {
        Registration previousRequest = Registration.builder().requesId(17L).build();
        when(requestRepository.findByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(List.of(previousRequest));
        when(appUserRepository.existsByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(false);
        when(otpService.blocksPanReuse(17L)).thenReturn(false);

        assertFalse(requestService.isPanBlocked(" abcde1234f "));
        verify(otpService).blocksPanReuse(17L);
    }

    @Test
    void verifiedOrUnexpiredOtpBlocksPanReuse() {
        Registration previousRequest = Registration.builder().requesId(18L).build();
        when(requestRepository.findByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(List.of(previousRequest));
        when(appUserRepository.existsByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(false);
        when(otpService.blocksPanReuse(18L)).thenReturn(true);

        org.junit.jupiter.api.Assertions.assertTrue(requestService.isPanBlocked("ABCDE1234F"));
    }

    @Test
    void farmerAccountWithPanAlwaysBlocksPanReuse() {
        when(appUserRepository.existsByPanNumberIgnoreCase("ABCDE1234F")).thenReturn(true);

        org.junit.jupiter.api.Assertions.assertTrue(requestService.isPanBlocked("ABCDE1234F"));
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