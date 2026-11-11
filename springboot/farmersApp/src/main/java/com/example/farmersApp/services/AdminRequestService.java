package com.example.farmersApp.services;

import com.example.farmersApp.dtos.RequestDecisionDto;
import com.example.farmersApp.dtos.RequestDecisionResponse;
import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class AdminRequestService {

    @Autowired
    private RequestRepository requestRepository;

    @Autowired
    private MasterProvisioningService masterProvisioningService;

    @Autowired
    private Pg1RegistrationStatusService pg1RegistrationStatusService;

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
            return RequestDecisionResponse.builder()
                    .success(true)
                    .message("Request rejected. Status saved. Notification can be sent later.")
                    .requestId(updated.getRequesId())
                    .status(VerificationStatus.REJECTED)
                    .build();
        }

        MasterProvisioningService.ProvisionResult provisionResult =
                masterProvisioningService.provisionApprovedUser(registration);

        Registration updated = pg1RegistrationStatusService.updateStatus(
                registration.getRequesId(), VerificationStatus.APPROVED, decision.getRemarks());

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
