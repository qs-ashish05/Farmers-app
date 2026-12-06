package com.example.farmersApp.services;

import com.example.farmersApp.dtos.RequestDecisionDto;
import com.example.farmersApp.dtos.RequestDecisionResponse;
import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class AdminRequestService {

    private static final Logger LOGGER = Logger.getLogger(AdminRequestService.class.getName());

    @Autowired
    private RequestRepository requestRepository;

    @Autowired
    private MasterProvisioningService masterProvisioningService;

    @Autowired
    private Pg1RegistrationStatusService pg1RegistrationStatusService;

    @Autowired
    private EmailNotificationService emailNotificationService;

    public RequestDecisionResponse decide(RequestDecisionDto decision) {
        if (decision.getReqId() == null) {
            return failure("req_id is required.");
        }
        if (decision.getStatus() == null
                || (decision.getStatus() != VerificationStatus.APPROVED
                && decision.getStatus() != VerificationStatus.REJECTED)) {
            return failure("status must be APPROVED or REJECTED.");
        }

        Registration registration = requestRepository.findById(decision.getReqId())
                .orElse(null);
        if (registration == null) {
            return failure("Registration not found for req_id: " + decision.getReqId());
        }

        if (registration.getVerificationStatus() == VerificationStatus.APPROVED
                || registration.getVerificationStatus() == VerificationStatus.REJECTED) {
            return failure("Request has already been " + registration.getVerificationStatus() + ".");
        }

        if (registration.getVerificationStatus() != VerificationStatus.VERIFIED) {
            return failure("Only OTP-verified requests can be approved or rejected. Current status: "
                    + registration.getVerificationStatus());
        }

        if (decision.getStatus() == VerificationStatus.REJECTED) {
            Registration updated = pg1RegistrationStatusService.updateStatus(
                    decision.getReqId(), VerificationStatus.REJECTED, decision.getRemarks());
            try {
                emailNotificationService.sendFarmerRejection(
                        registration.getEmailId(), decision.getRemarks());
            } catch (RuntimeException exception) {
                LOGGER.log(Level.WARNING, "Farmer request was rejected, but the rejection email could not be prepared.",
                        exception);
            }
            requestRepository.deleteById(decision.getReqId());
            return RequestDecisionResponse.builder()
                    .success(true)
                    .message("Request rejected and removed. You can register again using this PAN.")
                    .requestId(updated.getRequesId())
                    .status(VerificationStatus.REJECTED)
                    .build();
        }

        MasterProvisioningService.ProvisionResult provisionResult =
                masterProvisioningService.provisionApprovedUser(registration);

        Registration updated = pg1RegistrationStatusService.updateStatus(
                registration.getRequesId(), VerificationStatus.APPROVED, decision.getRemarks());
        try {
            emailNotificationService.sendFarmerApproval(
                    registration.getEmailId(), provisionResult.userId(), provisionResult.plainPassword());
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "Farmer was approved, but the approval email could not be prepared.", exception);
        }

        return RequestDecisionResponse.builder()
                .success(true)
                .message("Request approved. User provisioned in masterDb.")
                .requestId(updated.getRequesId())
                .status(VerificationStatus.APPROVED)
                .userId(provisionResult.userId())
                .temporaryPassword(provisionResult.plainPassword())
                .build();
    }

    private RequestDecisionResponse failure(String message) {
        return RequestDecisionResponse.builder()
                .success(false)
                .message(message)
                .build();
    }
}
