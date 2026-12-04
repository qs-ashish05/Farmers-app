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

import java.util.Locale;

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
    public ProvisionResult reserveUserCredentials(String emailId) {
        return reserveUserCredentials(emailId, null);
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public ProvisionResult reserveUserCredentials(Registration registration) {
        if (registration == null) {
            throw new IllegalArgumentException("Registration is required to reserve User credentials.");
        }
        return reserveUserCredentials(registration.getEmailId(), registration);
    }

    private ProvisionResult reserveUserCredentials(String emailId, Registration registration) {
        String userId = normalizeEmail(emailId);
        if (userId == null || isEmailInUse(userId)) {
            throw new IllegalArgumentException("An account or registration already exists for this email.");
        }

        String plainPassword = PasswordUtil.generateRandomPassword(10);
        userCredentialsRepository.save(UserCredentials.builder()
                .userId(userId)
                .password(plainPassword)
                .role(Roles.USER)
                .isActive(registration != null)
                .build());

        if (registration != null) {
            String addressNumber = PasswordUtil.generateRefId("ADDR-");
            registration.setPanNumber(null);
            addressRepository.save(Address.builder()
                    .addressNumber(addressNumber)
                    .line1(registration.getAdrcLine1())
                    .line2(registration.getAdrcLine2())
                    .state(registration.getState())
                    .city(registration.getCity())
                    .pincode(registration.getPincode())
                    .build());
            appUserRepository.save(AppUser.builder()
                    .userId(userId)
                    .role(Roles.USER)
                    .panNumber(null)
                    .fullName(registration.getFullName())
                    .password(plainPassword)
                    .addressNumber(addressNumber)
                    .isActive(true)
                    .build());
            contactDetailsRepository.save(ContactDetails.builder()
                    .userId(userId)
                    .emailId(userId)
                    .phoneNumber(registration.getPhoneNumber())
                    .build());
        }
        return new ProvisionResult(userId, plainPassword);
    }

    public boolean isEmailInUse(String emailId) {
        String userId = normalizeEmail(emailId);
        if (userId == null) {
            return false;
        }
        return userCredentialsRepository.existsById(userId)
                || appUserRepository.existsById(userId)
                || contactDetailsRepository.existsByEmailIdIgnoreCase(userId);
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public void releaseUserSignup(String userId) {
        userCredentialsRepository.findById(userId)
                .filter(credentials -> credentials.getRole() == Roles.USER)
                .ifPresent(credentials -> {
                    appUserRepository.findById(userId)
                            .filter(user -> user.getRole() == Roles.USER)
                            .ifPresent(user -> {
                                appUserRepository.delete(user);
                                if (user.getAddressNumber() != null) {
                                    addressRepository.deleteById(user.getAddressNumber());
                                }
                            });
                    contactDetailsRepository.deleteById(userId);
                    userCredentialsRepository.deleteById(userId);
                });
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public ProvisionResult provisionApprovedUser(Registration registration) {
        String requestId = String.valueOf(registration.getRequesId());

        if (masterRegistrationRepository.existsById(requestId)) {
            throw new RuntimeException("Request already provisioned in master DB: " + requestId);
        }

        Roles role = parseRole(registration.getRole());
        UserCredentials pendingUserCredentials = null;
        String userId;
        String plainPassword;
        if (role == Roles.USER) {
            userId = normalizeEmail(registration.getEmailId());
            if (userId == null) {
                throw new IllegalArgumentException("Email is required to provision a User account.");
            }
            pendingUserCredentials = userCredentialsRepository.findById(userId).orElse(null);
            if (pendingUserCredentials != null) {
                if (pendingUserCredentials.getRole() != Roles.USER || pendingUserCredentials.isActive()) {
                    throw new IllegalArgumentException("A User account already exists for email: " + userId);
                }
                plainPassword = pendingUserCredentials.getPassword();
            } else {
                if (isEmailInUse(userId)) {
                    throw new IllegalArgumentException("An account already exists for email: " + userId);
                }
                plainPassword = PasswordUtil.generateRandomPassword(10);
            }
        } else {
            userId = PasswordUtil.generateSixDigitUserId(userCredentialsRepository::existsById);
            plainPassword = PasswordUtil.generateRandomPassword(10);
        }

        AppUser pendingUser = role == Roles.USER
                ? appUserRepository.findById(userId)
                .filter(user -> user.getRole() == Roles.USER && !user.isActive())
                .orElse(null)
                : null;
        String addressNumber = pendingUser != null && pendingUser.getAddressNumber() != null
                ? pendingUser.getAddressNumber()
                : PasswordUtil.generateRefId("ADDR-");
        String documentNumber = role == Roles.USER ? null : PasswordUtil.generateRefId("DOC-");
        String bankNumber = role == Roles.USER ? null : PasswordUtil.generateRefId("BANK-");

        addressRepository.save(Address.builder()
                .addressNumber(addressNumber)
                .line1(registration.getAdrcLine1())
                .line2(registration.getAdrcLine2())
                .state(registration.getState())
                .city(registration.getCity())
                .pincode(registration.getPincode())
                .build());

        if (role != Roles.USER) {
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
        }

        appUserRepository.save(AppUser.builder()
                .userId(userId)
                .role(role)
                .panNumber(role == Roles.USER ? null : registration.getPanNumber())
                .fullName(registration.getFullName())
                .password(plainPassword)
                .documentNumber(role == Roles.USER ? null : documentNumber)
                .addressNumber(addressNumber)
                .bankNumber(role == Roles.USER ? null : bankNumber)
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

        UserCredentials credentials = pendingUserCredentials == null
                ? UserCredentials.builder().userId(userId).role(role).build()
                : pendingUserCredentials;
        credentials.setPassword(plainPassword);
        credentials.setRole(role);
        credentials.setActive(true);
        userCredentialsRepository.save(credentials);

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

    private String normalizeEmail(String emailId) {
        return emailId == null || emailId.isBlank()
                ? null
                : emailId.trim().toLowerCase(Locale.ROOT);
    }
}
