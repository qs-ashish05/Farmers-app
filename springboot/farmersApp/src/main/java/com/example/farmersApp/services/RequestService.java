package com.example.farmersApp.services;

import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class RequestService {

    private static final List<VerificationStatus> PENDING_REQUEST_STATUSES = List.of(
            VerificationStatus.PENDING,
            VerificationStatus.VERIFIED
    );

    @Autowired
    private RequestRepository requestRepository;

    @Autowired
    private OtpService otpService;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private MasterProvisioningService masterProvisioningService;

    @Autowired
    private DocumentService documentService;

    public boolean isUserEmailInUse(String emailId) {
        return requestRepository.existsByEmailIdIgnoreCase(emailId)
                || masterProvisioningService.isEmailInUse(emailId);
    }

    public boolean isFarmerEmailInUse(String emailId) {
        if (emailId == null || emailId.isBlank()) {
            return false;
        }
        return masterProvisioningService.isEmailInUse(emailId)
                || requestRepository.findByEmailIdIgnoreCase(emailId).stream()
                .anyMatch(registration -> !canReuseEmail(registration));
    }

    public boolean isPanBlocked(String panNumber) {
        String normalizedPan = normalizePan(panNumber);
        if (normalizedPan == null) {
            return false;
        }
        if (appUserRepository.existsByPanNumberIgnoreCase(normalizedPan)) {
            return true;
        }
        return requestRepository.findByPanNumberIgnoreCase(normalizedPan).stream()
                .anyMatch(registration -> registration.getRequesId() == null
                        || otpService.blocksPanReuse(registration.getRequesId()));
    }

    @Transactional(transactionManager = "pg1TransactionManager")
    public Registration saveRegistrationWithOtp(Registration registration, String phoneNumber) {
        registration.setPanNumber(normalizePan(registration.getPanNumber()));
        if ("FARMER".equalsIgnoreCase(registration.getRole())) {
            replaceReusableRegistrationsForEmail(registration.getEmailId());
        }
        Registration savedRegistration = requestRepository.save(registration);

        String otp = otpService.generateOtp();
        otpService.saveOtp(savedRegistration.getRequesId(), savedRegistration.getEmailId(), phoneNumber, otp);

        return savedRegistration;
    }

    private void replaceReusableRegistrationsForEmail(String emailId) {
        if (emailId == null || emailId.isBlank()) {
            return;
        }
        if (masterProvisioningService.isEmailInUse(emailId)) {
            throw new IllegalStateException("An active account already exists for this email.");
        }

        List<Registration> existingRegistrations = requestRepository.findByEmailIdIgnoreCase(emailId);
        for (Registration existing : existingRegistrations) {
            if (!canReuseEmail(existing)) {
                throw new IllegalStateException("A verified registration already exists for this email.");
            }
        }

        for (Registration existing : existingRegistrations) {
            Long requestId = existing.getRequesId();
            if (requestId != null) {
                otpService.deleteOtp(requestId);
                documentService.deleteDocumentsByRequestId(String.valueOf(requestId));
            }
            requestRepository.delete(existing);
        }
        requestRepository.flush();
    }

    private boolean canReuseEmail(Registration registration) {
        if (!"FARMER".equalsIgnoreCase(registration.getRole())) {
            return false;
        }
        VerificationStatus status = registration.getVerificationStatus();
        if (status == VerificationStatus.REJECTED) {
            return true;
        }
        if (registration.getRequesId() == null
                || status == VerificationStatus.VERIFIED
                || status == VerificationStatus.APPROVED) {
            return false;
        }
        return !otpService.isVerified(registration.getRequesId());
    }

    @Transactional(transactionManager = "pg1TransactionManager")
    public Registration processVerifiedRequest(Long requestId) {
        Registration registration = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Registration not found with id: " + requestId));

        if (registration.getVerificationStatus() == VerificationStatus.VERIFIED
                || registration.getVerificationStatus() == VerificationStatus.APPROVED
                || registration.getVerificationStatus() == VerificationStatus.REJECTED) {
            throw new RuntimeException("This request has already been processed. Duplicate execution is not allowed.");
        }

        registration.setVerificationStatus("USER".equalsIgnoreCase(registration.getRole())
                ? VerificationStatus.APPROVED
                : VerificationStatus.VERIFIED);
        Registration updatedRegistration = requestRepository.save(registration);

        executeBusinessLogic(updatedRegistration);

        return updatedRegistration;
    }

    @Transactional(transactionManager = "pg1TransactionManager")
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

    public Optional<Registration> findRegistrationById(Long id) {
        return requestRepository.findById(id);
    }

    public List<Registration> getAllRegistrations() {
        return requestRepository.findAll();
    }

    public List<Registration> getPendingRequests() {
        return requestRepository.findByVerificationStatusIn(PENDING_REQUEST_STATUSES);
    }

    public Optional<Registration> getLatestRequestByPan(String panNumber) {
        String normalizedPan = normalizePan(panNumber);
        if (normalizedPan == null) {
            return Optional.empty();
        }
        return requestRepository.findFirstByPanNumberIgnoreCaseOrderByRequesIdDesc(normalizedPan);
    }

    public void deleteRegistration(Long id) {
        requestRepository.deleteById(id);
    }

    public static String normalizePan(String panNumber) {
        if (panNumber == null || panNumber.isBlank()) {
            return null;
        }
        return panNumber.trim().toUpperCase();
    }
}
