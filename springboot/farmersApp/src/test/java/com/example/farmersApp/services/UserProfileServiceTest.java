package com.example.farmersApp.services;

import com.example.farmersApp.dtos.UserAddressUpdateRequest;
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
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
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

    @Test
    void updatesOwnAddressWithoutChangingItsAddressNumber() {
        AppUser user = AppUser.builder()
                .userId("buyer@example.com")
                .role(Roles.USER)
                .fullName("Buyer Name")
                .addressNumber("ADDR-123")
                .build();
        Address address = Address.builder().addressNumber("ADDR-123").build();
        ContactDetails contact = ContactDetails.builder()
                .userId("buyer@example.com")
                .emailId("buyer@example.com")
                .build();
        when(appUserRepository.findById("buyer@example.com")).thenReturn(Optional.of(user));
        when(addressRepository.findById("ADDR-123")).thenReturn(Optional.of(address));
        when(addressRepository.save(address)).thenReturn(address);
        when(contactDetailsRepository.findById("buyer@example.com")).thenReturn(Optional.of(contact));

        var information = userProfileService.updateUserAddress("buyer@example.com",
                new UserAddressUpdateRequest("  50 New Road ", " Unit 3 ", "New State", "New City", "54321"));

        assertTrue(information.isPresent());
        assertEquals("ADDR-123", information.get().addressNumber());
        assertEquals("50 New Road", information.get().addressLine1());
        assertEquals("Unit 3", information.get().addressLine2());
        assertEquals("New State", information.get().state());
        assertEquals("New City", information.get().city());
        assertEquals("54321", information.get().pincode());
        verify(addressRepository).save(address);
        verify(appUserRepository, never()).save(any(AppUser.class));
    }

    @Test
    void createsAndLinksAddressWhenUserDoesNotHaveAnAddressNumber() {
        AppUser user = AppUser.builder()
                .userId("buyer@example.com")
                .role(Roles.USER)
                .fullName("Buyer Name")
                .build();
        when(appUserRepository.findById("buyer@example.com")).thenReturn(Optional.of(user));
        when(addressRepository.save(any(Address.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(contactDetailsRepository.findById("buyer@example.com")).thenReturn(Optional.empty());

        var information = userProfileService.updateUserAddress("buyer@example.com",
                new UserAddressUpdateRequest("50 New Road", null, "New State", "New City", "54321"));

        assertTrue(information.isPresent());
        assertTrue(information.get().addressNumber().startsWith("ADDR-"));
        assertEquals(information.get().addressNumber(), user.getAddressNumber());
        assertEquals("50 New Road", information.get().addressLine1());
        verify(addressRepository).save(any(Address.class));
        verify(appUserRepository).save(user);
    }

    @Test
    void rejectsAddressUpdateWhenRequiredFieldsAreMissing() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> userProfileService.updateUserAddress("buyer@example.com",
                        new UserAddressUpdateRequest(" ", null, "State", "City", "12345")));

        assertEquals(400, exception.getStatusCode().value());
        verify(appUserRepository, never()).findById("buyer@example.com");
    }
}