package com.example.farmersApp.services;

import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.repositories.AddressRepository;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private ContactDetailsRepository contactDetailsRepository;

    @InjectMocks
    private UserProfileService userProfileService;

    @Test
    void retrievesUserAndAddressByCaseInsensitiveEmail() {
        AppUser user = AppUser.builder()
                .userId("buyer@example.com")
                .role(Roles.USER)
                .fullName("Buyer Name")
                .addressNumber("ADDR-123")
                .build();
        Address address = Address.builder()
                .addressNumber("ADDR-123")
                .line1("12 Main Road")
                .line2("Apartment 4")
                .state("State")
                .city("City")
                .pincode("12345")
                .build();
        ContactDetails contact = ContactDetails.builder()
                .userId("buyer@example.com")
                .emailId("buyer@example.com")
                .phoneNumber("+15551234567")
                .build();
        when(appUserRepository.findById("buyer@example.com")).thenReturn(Optional.of(user));
        when(addressRepository.findById("ADDR-123")).thenReturn(Optional.of(address));
        when(contactDetailsRepository.findById("buyer@example.com")).thenReturn(Optional.of(contact));

        var information = userProfileService.getUserInformation(" Buyer@Example.com ");

        assertTrue(information.isPresent());
        assertEquals("buyer@example.com", information.get().userId());
        assertEquals(Roles.USER, information.get().role());
        assertEquals("Buyer Name", information.get().fullName());
        assertEquals("buyer@example.com", information.get().emailId());
        assertEquals("+15551234567", information.get().phoneNumber());
        assertEquals("ADDR-123", information.get().addressNumber());
        assertEquals("12 Main Road", information.get().addressLine1());
        assertEquals("Apartment 4", information.get().addressLine2());
        assertEquals("State", information.get().state());
        assertEquals("City", information.get().city());
        assertEquals("12345", information.get().pincode());
        verify(appUserRepository).findById("buyer@example.com");
    }
}