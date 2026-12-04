package com.example.farmersApp.services;

import com.example.farmersApp.dtos.UserInformationResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.repositories.AddressRepository;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        return Optional.of(new UserInformationResponse(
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
                address == null ? null : address.getPincode()));
    }
}