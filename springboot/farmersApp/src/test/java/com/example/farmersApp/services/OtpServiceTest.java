package com.example.farmersApp.services;

import com.example.farmersApp.enums.OtpStatus;
import com.example.farmersApp.models.Otp;
import com.example.farmersApp.repositories.OtpRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
        assertEquals(60, Duration.between(savedOtp.getCreatedAt(), savedOtp.getExpiresAt()).toSeconds());
        ArgumentCaptor<Otp> otpCaptor = ArgumentCaptor.forClass(Otp.class);
        verify(otpRepository).save(otpCaptor.capture());
        assertEquals("buyer@example.com", otpCaptor.getValue().getEmailId());
    }

    @Test
    void regeneratesExpiredOtpAndResetsVerificationAttempts() {
        Otp otp = Otp.builder()
                .requestId(45L)
                .otp("0000")
                .createdAt(java.time.LocalDateTime.now().minusMinutes(2))
                .expiresAt(java.time.LocalDateTime.now().minusSeconds(1))
                .attempts(3)
                .status(OtpStatus.EXPIRED)
                .build();
        when(otpRepository.findByRequestId(45L)).thenReturn(java.util.Optional.of(otp));
        when(otpRepository.save(otp)).thenReturn(otp);

        Otp regeneratedOtp = otpService.regenerateOtp(45L);

        assertEquals(60, Duration.between(regeneratedOtp.getCreatedAt(), regeneratedOtp.getExpiresAt()).toSeconds());
        assertEquals(0, regeneratedOtp.getAttempts());
        assertEquals(OtpStatus.PENDING, regeneratedOtp.getStatus());
        org.junit.jupiter.api.Assertions.assertNotEquals("0000", regeneratedOtp.getOtp());
        verify(otpRepository).save(otp);
    }

    @Test
    void doesNotRegenerateOtpBeforeItExpires() {
        Otp otp = Otp.builder()
                .requestId(46L)
                .otp("1234")
                .expiresAt(java.time.LocalDateTime.now().plusSeconds(30))
                .status(OtpStatus.PENDING)
                .build();
        when(otpRepository.findByRequestId(46L)).thenReturn(java.util.Optional.of(otp));

        assertThrows(IllegalStateException.class, () -> otpService.regenerateOtp(46L));
        org.mockito.Mockito.verify(otpRepository, org.mockito.Mockito.never()).save(otp);
    }

    @Test
    void blocksPanReuseForVerifiedOtpEvenAfterExpiry() {
        Otp otp = Otp.builder()
                .requestId(47L)
                .expiresAt(LocalDateTime.now().minusMinutes(1))
                .verified(true)
                .status(OtpStatus.VERIFIED)
                .build();
        when(otpRepository.findByRequestId(47L)).thenReturn(java.util.Optional.of(otp));

        org.junit.jupiter.api.Assertions.assertTrue(otpService.blocksPanReuse(47L));
    }

    @Test
    void allowsPanReuseForUnverifiedExpiredOtp() {
        Otp otp = Otp.builder()
                .requestId(48L)
                .expiresAt(LocalDateTime.now().minusSeconds(1))
                .verified(false)
                .status(OtpStatus.EXPIRED)
                .build();
        when(otpRepository.findByRequestId(48L)).thenReturn(java.util.Optional.of(otp));

        org.junit.jupiter.api.Assertions.assertFalse(otpService.blocksPanReuse(48L));
    }

    @Test
    void blocksPanReuseForUnverifiedUnexpiredOtp() {
        Otp otp = Otp.builder()
                .requestId(49L)
                .expiresAt(LocalDateTime.now().plusSeconds(30))
                .verified(false)
                .status(OtpStatus.PENDING)
                .build();
        when(otpRepository.findByRequestId(49L)).thenReturn(java.util.Optional.of(otp));

        org.junit.jupiter.api.Assertions.assertTrue(otpService.blocksPanReuse(49L));
    }

    @Test
    void blocksPanReuseWhenOtpRecordIsMissing() {
        when(otpRepository.findByRequestId(50L)).thenReturn(java.util.Optional.empty());

        org.junit.jupiter.api.Assertions.assertTrue(otpService.blocksPanReuse(50L));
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