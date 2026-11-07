package com.example.farmersApp.services;

import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestService {

    @Autowired
    private RequestRepository requestRepository;

    @Autowired
    private OtpService otpService;

    @Transactional
    public Registration saveRegistrationWithOtp(Registration registration, String phoneNumber) {
        Registration savedRegistration = requestRepository.save(registration);

        String otp = otpService.generateOtp();
        System.out.println("otp is - " + otp);
        otpService.saveOtp(savedRegistration.getRequesId(), phoneNumber, otp);

        return savedRegistration;
    }

    @Transactional
    public Registration processVerifiedRequest(Long requestId) {
        Registration registration = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Registration not found with id: " + requestId));

        if (registration.getVerificationStatus() == VerificationStatus.VERIFIED) {
            throw new RuntimeException("This request has already been processed. Duplicate execution is not allowed.");
        }

        registration.setVerificationStatus(VerificationStatus.VERIFIED);
        Registration updatedRegistration = requestRepository.save(registration);

        executeBusinessLogic(updatedRegistration);

        return updatedRegistration;
    }

    @Transactional
    public void markRequestAsFailed(Long requestId) {
        Registration registration = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Registration not found with id: " + requestId));

        registration.setVerificationStatus(VerificationStatus.FAILED);
        requestRepository.save(registration);
    }

    private void executeBusinessLogic(Registration registration) {
        System.out.println("Executing business logic for registration ID: " + registration.getRequesId());
        System.out.println("Farmer name: " + registration.getFirstName() + " " + registration.getLastName());
        System.out.println("Role: " + registration.getRole());
        System.out.println("Email: " + registration.getEmailId());
        System.out.println("Business logic completed successfully.");
    }

    public Registration getRegistrationById(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Registration not found with id: " + id));
    }

    public java.util.List<Registration> getAllRegistrations() {
        return requestRepository.findAll();
    }

    public void deleteRegistration(Long id) {
        requestRepository.deleteById(id);
    }
}
