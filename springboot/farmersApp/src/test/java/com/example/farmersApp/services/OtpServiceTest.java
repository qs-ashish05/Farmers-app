package com.example.farmersApp.services;

import com.example.farmersApp.models.Otp;
import com.example.farmersApp.repositories.OtpRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock
    private OtpRepository otpRepository;

    @Mock
    private OtpSmsService otpSmsService;

    @Mock
    private EmailNotificationService emailNotificationService;

    @InjectMocks
    private OtpService otpService;

    @Test
    void savesEmailOnOtpRecord() {
        when(otpRepository.save(org.mockito.ArgumentMatchers.any(Otp.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Otp savedOtp = otpService.saveOtp(42L, "buyer@example.com", "+15551234567", "1234");

        assertEquals("buyer@example.com", savedOtp.getEmailId());
        ArgumentCaptor<Otp> otpCaptor = ArgumentCaptor.forClass(Otp.class);
        verify(otpRepository).save(otpCaptor.capture());
        assertEquals("buyer@example.com", otpCaptor.getValue().getEmailId());
    }

    @Test
    void sendsSavedOtpToFarmerEmail() {
        Otp otp = Otp.builder()
                .requestId(43L)
                .emailId("farmer@example.com")
                .phoneNumber("+15551234567")
                .otp("5832")
                .build();
        when(otpRepository.findByRequestId(43L)).thenReturn(java.util.Optional.of(otp));
        when(emailNotificationService.sendFarmerOtp("farmer@example.com", "5832")).thenReturn(true);

        assertEquals(true, otpService.sendOtpEmail(43L));
        verify(emailNotificationService).sendFarmerOtp("farmer@example.com", "5832");
    }

    @Test
    void sendsSavedOtpToUserEmail() {
        Otp otp = Otp.builder()
                .requestId(44L)
                .emailId("buyer@example.com")
                .phoneNumber("+15551234567")
                .otp("6941")
                .build();
        when(otpRepository.findByRequestId(44L)).thenReturn(java.util.Optional.of(otp));
        when(emailNotificationService.sendUserOtp("buyer@example.com", "6941")).thenReturn(true);

        assertEquals(true, otpService.sendUserOtpEmail(44L));
        verify(emailNotificationService).sendUserOtp("buyer@example.com", "6941");
    }
}