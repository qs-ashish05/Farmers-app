package com.example.farmersApp.services;

import com.example.farmersApp.dtos.UserAddressUpdateRequest;
import com.example.farmersApp.dtos.UserInformationResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.repositories.AddressRepository;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import com.example.farmersApp.utils.PasswordUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Locale;
import java.util.Optional;

@Service
public class UserProfileService {

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private AddressRepository addressRepository;

    @Autowired
    private ContactDetailsRepository contactDetailsRepository;

    @Transactional(readOnly = true, transactionManager = "masterTransactionManager")
    public Optional<UserInformationResponse> getUserInformation(String emailId) {
        if (emailId == null || emailId.isBlank()) {
            return Optional.empty();
        }

        String userId = emailId.trim().toLowerCase(Locale.ROOT);
        AppUser user = appUserRepository.findById(userId).orElse(null);
        if (user == null || user.getRole() != Roles.USER) {
            return Optional.empty();
        }

        Address address = user.getAddressNumber() == null
                ? null
                : addressRepository.findById(user.getAddressNumber()).orElse(null);
        ContactDetails contact = contactDetailsRepository.findById(userId).orElse(null);
        return Optional.of(toResponse(user, address, contact));
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public Optional<UserInformationResponse> updateUserAddress(String userId, UserAddressUpdateRequest request) {
        if (request == null || isBlank(request.addressLine1()) || isBlank(request.state())
                || isBlank(request.city()) || isBlank(request.pincode())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Address line 1, state, city, and pincode are required.");
        }

        String normalizedUserId = userId == null ? "" : userId.trim().toLowerCase(Locale.ROOT);
        AppUser user = appUserRepository.findById(normalizedUserId).orElse(null);
        if (user == null || user.getRole() != Roles.USER) {
            return Optional.empty();
        }

        String addressNumber = user.getAddressNumber();
        Address address = addressNumber == null
                ? null
                : addressRepository.findById(addressNumber).orElse(null);
        boolean addressLinkChanged = false;
        if (address == null) {
            if (addressNumber == null) {
                addressNumber = PasswordUtil.generateRefId("ADDR-");
                user.setAddressNumber(addressNumber);
                addressLinkChanged = true;
            }
            address = Address.builder().addressNumber(addressNumber).build();
        }

        address.setLine1(request.addressLine1().trim());
        address.setLine2(normalizeOptional(request.addressLine2()));
        address.setState(request.state().trim());
        address.setCity(request.city().trim());
        address.setPincode(request.pincode().trim());
        Address savedAddress = addressRepository.save(address);
        if (addressLinkChanged) {
            appUserRepository.save(user);
        }

        ContactDetails contact = contactDetailsRepository.findById(normalizedUserId).orElse(null);
        return Optional.of(toResponse(user, savedAddress, contact));
    }

    private UserInformationResponse toResponse(AppUser user, Address address, ContactDetails contact) {
        return new UserInformationResponse(
                user.getUserId(),
                user.getRole(),
                user.getFullName(),
                contact == null ? null : contact.getEmailId(),
                contact == null ? null : contact.getPhoneNumber(),
                user.getAddressNumber(),
                address == null ? null : address.getLine1(),
                address == null ? null : address.getLine2(),
                address == null ? null : address.getState(),
                address == null ? null : address.getCity(),
                address == null ? null : address.getPincode());
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String normalizeOptional(String value) {
        return isBlank(value) ? null : value.trim();
    }
}