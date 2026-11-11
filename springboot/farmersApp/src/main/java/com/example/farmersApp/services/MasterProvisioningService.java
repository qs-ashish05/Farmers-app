package com.example.farmersApp.services;

import com.example.farmersApp.enums.MasterRegStatus;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.*;
import com.example.farmersApp.master.repositories.*;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.utils.PasswordUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MasterProvisioningService {

    @Autowired
    private AddressRepository addressRepository;

    @Autowired
    private DmsDocumentRepository dmsDocumentRepository;

    @Autowired
    private BankDetailsRepository bankDetailsRepository;

    @Autowired
    private ContactDetailsRepository contactDetailsRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private MasterRegistrationRepository masterRegistrationRepository;

    @Autowired
    private UserCredentialsRepository userCredentialsRepository;

    public record ProvisionResult(String userId, String plainPassword) {
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public ProvisionResult provisionApprovedUser(Registration registration) {
        String requestId = String.valueOf(registration.getRequesId());

        if (masterRegistrationRepository.existsById(requestId)) {
            throw new RuntimeException("Request already provisioned in master DB: " + requestId);
        }

        String userId = PasswordUtil.generateSixDigitUserId(userCredentialsRepository::existsById);
        String plainPassword = PasswordUtil.generateRandomPassword(10);
        String hashedPassword = PasswordUtil.hash(plainPassword);

        String addressNumber = PasswordUtil.generateRefId("ADDR-");
        String documentNumber = PasswordUtil.generateRefId("DOC-");
        String bankNumber = PasswordUtil.generateRefId("BANK-");

        addressRepository.save(Address.builder()
                .addressNumber(addressNumber)
                .line1(registration.getAdrcLine1())
                .line2(registration.getAdrcLine2())
                .state(registration.getState())
                .city(registration.getCity())
                .pincode(registration.getPincode())
                .build());

        // Document paths stored as MongoDB document IDs
        dmsDocumentRepository.save(DmsDocument.builder()
                .documentNumber(documentNumber)
                .panDoc(registration.getPanDocumentId())
                .bankDoc(registration.getBankDocumentId())
                .build());

        bankDetailsRepository.save(BankDetails.builder()
                .bankNumber(bankNumber)
                .accountNumber(registration.getAccountNumber())
                .ifscCode(registration.getIfscCode())
                .bankDoc(registration.getBankDocumentId())
                .build());

        Roles role = parseRole(registration.getRole());

        appUserRepository.save(AppUser.builder()
                .userId(userId)
                .role(role)
                .panNumber(registration.getPanNumber())
                .hashedPassword(hashedPassword)
                .documentNumber(documentNumber)
                .addressNumber(addressNumber)
                .bankNumber(bankNumber)
                .isActive(true)
                .build());

        contactDetailsRepository.save(ContactDetails.builder()
                .userId(userId)
                .emailId(registration.getEmailId())
                .phoneNumber(registration.getPhoneNumber())
                .build());

        masterRegistrationRepository.save(MasterRegistration.builder()
                .requestId(requestId)
                .role(role)
                .status(MasterRegStatus.A)
                .userId(userId)
                .documentNumber(documentNumber)
                .addressNumber(addressNumber)
                .build());

        userCredentialsRepository.save(UserCredentials.builder()
                .userId(userId)
                .password(hashedPassword)
                .role(role)
                .isActive(true)
                .build());

        return new ProvisionResult(userId, plainPassword);
    }

    private Roles parseRole(String role) {
        if (role == null || role.isBlank()) {
            return Roles.FARMER;
        }
        try {
            return Roles.valueOf(role.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return Roles.FARMER;
        }
    }
}
