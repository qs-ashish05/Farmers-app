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
}