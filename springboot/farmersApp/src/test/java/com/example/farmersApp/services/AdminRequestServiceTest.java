package com.example.farmersApp.services;

import com.example.farmersApp.dtos.RequestDecisionDto;
import com.example.farmersApp.dtos.RequestDecisionResponse;
import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminRequestServiceTest {

    @Mock
    private RequestRepository requestRepository;

    @Mock
    private MasterProvisioningService masterProvisioningService;

    @Mock
    private Pg1RegistrationStatusService pg1RegistrationStatusService;

    @Mock
    private EmailNotificationService emailNotificationService;

    @InjectMocks
    private AdminRequestService adminRequestService;

    @Test
    void sendsApprovalEmailAfterFarmerHasBeenApprovedAndProvisioned() {
        Registration registration = Registration.builder()
                .requesId(31L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        MasterProvisioningService.ProvisionResult credentials =
                new MasterProvisioningService.ProvisionResult("farmer@example.com", "TempPass123");
        when(requestRepository.findById(31L)).thenReturn(Optional.of(registration));
        when(masterProvisioningService.provisionApprovedUser(registration)).thenReturn(credentials);
        when(pg1RegistrationStatusService.updateStatus(31L, VerificationStatus.APPROVED, "Looks good"))
                .thenReturn(registration);

        RequestDecisionDto decision = RequestDecisionDto.builder()
                .reqId(31L)
                .status(VerificationStatus.APPROVED)
                .remarks("Looks good")
                .build();

        RequestDecisionResponse response = adminRequestService.decide(decision);

        assertTrue(response.isSuccess());
        InOrder inOrder = inOrder(pg1RegistrationStatusService, emailNotificationService);
        inOrder.verify(pg1RegistrationStatusService)
                .updateStatus(31L, VerificationStatus.APPROVED, "Looks good");
        inOrder.verify(emailNotificationService)
                .sendFarmerApproval("farmer@example.com", "farmer@example.com", "TempPass123");
        verify(masterProvisioningService).provisionApprovedUser(registration);
    }

    @Test
    void sendsRejectionEmailAfterRequestHasBeenRejected() {
        Registration registration = Registration.builder()
                .requesId(32L)
                .role("FARMER")
                .emailId("farmer@example.com")
                .verificationStatus(VerificationStatus.VERIFIED)
                .build();
        when(requestRepository.findById(32L)).thenReturn(Optional.of(registration));
        when(pg1RegistrationStatusService.updateStatus(32L, VerificationStatus.REJECTED, "Incomplete documents"))
                .thenReturn(registration);

        RequestDecisionDto decision = RequestDecisionDto.builder()
                .reqId(32L)
                .status(VerificationStatus.REJECTED)
                .remarks("Incomplete documents")
                .build();

        RequestDecisionResponse response = adminRequestService.decide(decision);

        assertTrue(response.isSuccess());
        InOrder inOrder = inOrder(pg1RegistrationStatusService, emailNotificationService, requestRepository);
        inOrder.verify(pg1RegistrationStatusService)
                .updateStatus(32L, VerificationStatus.REJECTED, "Incomplete documents");
        inOrder.verify(emailNotificationService)
                .sendFarmerRejection("farmer@example.com", "Incomplete documents");
        inOrder.verify(requestRepository).deleteById(32L);
    }
}