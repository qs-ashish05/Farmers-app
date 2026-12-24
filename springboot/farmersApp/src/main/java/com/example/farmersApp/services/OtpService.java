package com.example.farmersApp.services;

import com.example.farmersApp.enums.OtpStatus;
import com.example.farmersApp.models.Otp;
import com.example.farmersApp.repositories.OtpRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpService {

    @Autowired
    private OtpRepository otpRepository;

    @Autowired
    private OtpSmsService otpSmsService;

    @Autowired
    private EmailNotificationService emailNotificationService;

    private static final SecureRandom secureRandom = new SecureRandom();
    private static final int OTP_EXPIRY_MINUTES = 1;
    private static final int MAX_ATTEMPTS = 5;

    public String generateOtp() {
        int otp = 1000 + secureRandom.nextInt(9000);
        return String.valueOf(otp);
    }

//    private String hashOtp(String otp) {
//        try {
//            MessageDigest digest = MessageDigest.getInstance("SHA-256");
//            byte[] hash = digest.digest(otp.getBytes());
//            StringBuilder stringBuilder = new StringBuilder();
//            for (byte b : hash) {
//                stringBuilder.append(String.format("%02x", b));
//            }
//            return stringBuilder.toString();
//        } catch (NoSuchAlgorithmException e) {
//            throw new RuntimeException("SHA-256 algorithm not found", e);
//        }
//    }

    public Otp saveOtp(Long requestId, String emailId, String phoneNumber, String otp) {
//        String hashedOtp = hashOtp(otp);
//        String hashedOtp = hashOtp(otp.toString());
        LocalDateTime now = LocalDateTime.now();
        Otp otpRecord = Otp.builder()
                .requestId(requestId)
                .emailId(emailId)
                .phoneNumber(phoneNumber)
                .otp(otp)
                .createdAt(now)
                .expiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES))
                .attempts(0)
                .verified(false)
                .status(OtpStatus.PENDING)
                .build();
        return otpRepository.save(otpRecord);
    }

    public Otp regenerateOtp(Long requestId) {
        Otp otpRecord = otpRepository.findByRequestId(requestId)
                .orElseThrow(() -> new IllegalStateException("No OTP record found for request ID: " + requestId));
        if (otpRecord.isVerified() || otpRecord.getStatus() == OtpStatus.VERIFIED) {
            throw new IllegalStateException("A verified OTP cannot be regenerated.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (otpRecord.getExpiresAt() == null || now.isBefore(otpRecord.getExpiresAt())) {
            throw new IllegalStateException("The current OTP has not expired yet. Please wait until it expires.");
        }
        if (otpRecord.getStatus() != OtpStatus.PENDING && otpRecord.getStatus() != OtpStatus.EXPIRED) {
            throw new IllegalStateException("A new OTP cannot be generated for this request.");
        }

        otpRecord.setOtp(generateOtp());
        otpRecord.setCreatedAt(now);
        otpRecord.setExpiresAt(now.plusMinutes(OTP_EXPIRY_MINUTES));
        otpRecord.setAttempts(0);
        otpRecord.setVerified(false);
        otpRecord.setStatus(OtpStatus.PENDING);
        return otpRepository.save(otpRecord);
    }

    public boolean isPhoneNumberValidForSms(String phoneNumber) {
        return otpSmsService.isPhoneNumberValid(phoneNumber);
    }

    public boolean sendOtp(Long requestId) {
        Otp otpRecord = otpRepository.findByRequestId(requestId)
                .orElseThrow(() -> new RuntimeException("No OTP record found for request ID: " + requestId));
        return otpSmsService.sendOtp(otpRecord.getPhoneNumber(), otpRecord.getOtp());
    }

    public boolean sendOtpEmail(Long requestId) {
        return sendOtpEmail(requestId, false);
    }

    public boolean sendUserOtpEmail(Long requestId) {
        return sendOtpEmail(requestId, true);
    }

    private boolean sendOtpEmail(Long requestId, boolean userRegistration) {
        Otp otpRecord = otpRepository.findByRequestId(requestId)
                .orElseThrow(() -> new RuntimeException("No OTP record found for request ID: " + requestId));
        if (otpRecord.getEmailId() == null || otpRecord.getEmailId().isBlank()) {
            return false;
        }
        return userRegistration
                ? emailNotificationService.sendUserOtp(otpRecord.getEmailId(), otpRecord.getOtp())
                : emailNotificationService.sendFarmerOtp(otpRecord.getEmailId(), otpRecord.getOtp());
    }

    public OtpVerificationResult verifyOtp(Long requestId, String enteredOtp) {
        Otp otpRecord = otpRepository.findByRequestId(requestId)
                .orElseThrow(() -> new RuntimeException("No OTP record found for request ID: " + requestId));

        // Check if already verified
        if (otpRecord.isVerified() || otpRecord.getStatus() == OtpStatus.VERIFIED) {
            throw new RuntimeException("This request has already been verified. Duplicate verification is not allowed.");
        }

        // Check if OTP has expired
        if (!LocalDateTime.now().isBefore(otpRecord.getExpiresAt())) {
            otpRecord.setStatus(OtpStatus.EXPIRED);
            otpRepository.save(otpRecord);
            return new OtpVerificationResult(false, "OTP has expired. Please request a new OTP.");
        }

        // Check if max attempts exceeded
        if (otpRecord.getAttempts() >= MAX_ATTEMPTS) {
            otpRecord.setStatus(OtpStatus.FAILED);
            otpRepository.save(otpRecord);
            return new OtpVerificationResult(false, "Maximum number of attempts exceeded. Please request a new OTP.");
        }

        // Compare hashed OTP
//        String hashedEnteredOtp = hashOtp(enteredOtp);
        String hashedEnteredOtp = enteredOtp;
        if (!otpRecord.getOtp().equals(hashedEnteredOtp)) {
            // Increment attempts
            otpRecord.setAttempts(otpRecord.getAttempts() + 1);
            otpRepository.save(otpRecord);
            int remainingAttempts = MAX_ATTEMPTS - otpRecord.getAttempts();
            return new OtpVerificationResult(false, "Invalid OTP. " + remainingAttempts + " attempts remaining.");
        }

        // OTP is valid - mark as verified
        otpRecord.setVerified(true);
        otpRecord.setStatus(OtpStatus.VERIFIED);
        otpRepository.save(otpRecord);
        return new OtpVerificationResult(true, "OTP verified successfully.");
    }

    public boolean isVerified(Long requestId) {
        return otpRepository.findByRequestId(requestId)
                .map(otp -> otp.isVerified() || otp.getStatus() == OtpStatus.VERIFIED)
                .orElse(false);
    }

    public void deleteOtp(Long requestId) {
        otpRepository.deleteByRequestId(requestId);
    }

    public boolean blocksPanReuse(Long requestId) {
        return otpRepository.findByRequestId(requestId)
                .map(otp -> otp.isVerified()
                        || otp.getStatus() == OtpStatus.VERIFIED
                        || otp.getExpiresAt() == null
                        || LocalDateTime.now().isBefore(otp.getExpiresAt()))
                .orElse(true);
    }

    // Inner class for verification result
    public static class OtpVerificationResult {
        private final boolean success;
        private final String message;

        public OtpVerificationResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public boolean isSuccess() {
            return success;
        }

        public String getMessage() {
            return message;
        }
    }
}
