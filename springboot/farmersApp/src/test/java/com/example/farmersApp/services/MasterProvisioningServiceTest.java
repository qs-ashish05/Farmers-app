package com.example.farmersApp.services;

import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.ContactDetails;
import com.example.farmersApp.master.models.UserCredentials;
import com.example.farmersApp.master.repositories.AddressRepository;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.BankDetailsRepository;
import com.example.farmersApp.master.repositories.ContactDetailsRepository;
import com.example.farmersApp.master.repositories.DmsDocumentRepository;
import com.example.farmersApp.master.repositories.MasterRegistrationRepository;
import com.example.farmersApp.master.repositories.UserCredentialsRepository;
import com.example.farmersApp.models.Registration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MasterProvisioningServiceTest {

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private DmsDocumentRepository dmsDocumentRepository;

    @Mock
    private BankDetailsRepository bankDetailsRepository;

    @Mock
    private ContactDetailsRepository contactDetailsRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private MasterRegistrationRepository masterRegistrationRepository;

    @Mock
    private UserCredentialsRepository userCredentialsRepository;

    @InjectMocks
    private MasterProvisioningService masterProvisioningService;

    @Test
    void storesTheGeneratedPasswordVerbatimInBothMasterRecords() {
        Registration registration = Registration.builder()
                .requesId(501L)
                .role("FARMER")
                .build();
        when(masterRegistrationRepository.existsById("501")).thenReturn(false);

        MasterProvisioningService.ProvisionResult result =
                masterProvisioningService.provisionApprovedUser(registration);

        ArgumentCaptor<UserCredentials> credentialsCaptor = ArgumentCaptor.forClass(UserCredentials.class);
        ArgumentCaptor<AppUser> appUserCaptor = ArgumentCaptor.forClass(AppUser.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        verify(appUserRepository).save(appUserCaptor.capture());

        assertEquals(result.plainPassword(), credentialsCaptor.getValue().getPassword());
        assertEquals(result.plainPassword(), appUserCaptor.getValue().getPassword());
    }

    @Test
    void provisionsUserRoleWithEmailAsUserIdAndReusesReservedPassword() {
        String email = "buyer@example.com";
        String reservedPassword = "Reserved@123";
        Registration registration = Registration.builder()
                .requesId(502L)
                .role("USER")
                .emailId(email)
                .fullName("Buyer Name")
                .panNumber("SHOULD_NOT_BE_STORED")
                .phoneNumber("+15551234567")
                .adrcLine1("12 Main Road")
                .adrcLine2("Apartment 4")
                .state("State")
                .city("City")
                .pincode("12345")
                .build();
        UserCredentials pendingCredentials = UserCredentials.builder()
                .userId(email)
                .password(reservedPassword)
                .role(com.example.farmersApp.enums.Roles.USER)
                .isActive(false)
                .build();
        String pendingAddressNumber = "ADDR-PENDING";
        AppUser pendingUser = AppUser.builder()
                .userId(email)
                .role(com.example.farmersApp.enums.Roles.USER)
                .addressNumber(pendingAddressNumber)
                .isActive(false)
                .build();
        when(masterRegistrationRepository.existsById("502")).thenReturn(false);
        when(userCredentialsRepository.findById(email)).thenReturn(java.util.Optional.of(pendingCredentials));
        when(appUserRepository.findById(email)).thenReturn(java.util.Optional.of(pendingUser));

        MasterProvisioningService.ProvisionResult result =
                masterProvisioningService.provisionApprovedUser(registration);

        assertEquals(email, result.userId());
        assertEquals(reservedPassword, result.plainPassword());
        ArgumentCaptor<UserCredentials> credentialsCaptor = ArgumentCaptor.forClass(UserCredentials.class);
        ArgumentCaptor<AppUser> appUserCaptor = ArgumentCaptor.forClass(AppUser.class);
        ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
        ArgumentCaptor<ContactDetails> contactCaptor = ArgumentCaptor.forClass(ContactDetails.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        verify(appUserRepository).save(appUserCaptor.capture());
        verify(addressRepository).save(addressCaptor.capture());
        verify(contactDetailsRepository).save(contactCaptor.capture());
        assertEquals(reservedPassword, credentialsCaptor.getValue().getPassword());
        assertEquals(email, appUserCaptor.getValue().getUserId());
        assertEquals("Buyer Name", appUserCaptor.getValue().getFullName());
        assertEquals(reservedPassword, appUserCaptor.getValue().getPassword());
        assertEquals(com.example.farmersApp.enums.Roles.USER, appUserCaptor.getValue().getRole());
        assertNull(appUserCaptor.getValue().getPanNumber());
        assertEquals(pendingAddressNumber, appUserCaptor.getValue().getAddressNumber());
        assertTrue(appUserCaptor.getValue().isActive());
        assertTrue(credentialsCaptor.getValue().isActive());
        assertEquals(pendingAddressNumber, addressCaptor.getValue().getAddressNumber());
        assertEquals("12 Main Road", addressCaptor.getValue().getLine1());
        assertEquals("Apartment 4", addressCaptor.getValue().getLine2());
        assertEquals("State", addressCaptor.getValue().getState());
        assertEquals("City", addressCaptor.getValue().getCity());
        assertEquals("12345", addressCaptor.getValue().getPincode());
        assertEquals(email, contactCaptor.getValue().getEmailId());
        assertEquals("+15551234567", contactCaptor.getValue().getPhoneNumber());
    }

    @Test
    void signupStoresActiveUserProfileAndItsAddressInMasterDatabase() {
        String email = "buyer@example.com";
        when(userCredentialsRepository.existsById(email)).thenReturn(false);
        when(appUserRepository.existsById(email)).thenReturn(false);
        when(contactDetailsRepository.existsByEmailIdIgnoreCase(email)).thenReturn(false);
        Registration registration = Registration.builder()
                .role("USER")
                .emailId(email)
                .fullName("Buyer Name")
                .panNumber("SHOULD_NOT_BE_STORED")
                .phoneNumber("+15551234567")
                .adrcLine1("12 Main Road")
                .adrcLine2("Apartment 4")
                .state("State")
                .city("City")
                .pincode("12345")
                .build();

        MasterProvisioningService.ProvisionResult result =
                masterProvisioningService.reserveUserCredentials(registration);

        ArgumentCaptor<UserCredentials> credentialsCaptor = ArgumentCaptor.forClass(UserCredentials.class);
        ArgumentCaptor<AppUser> appUserCaptor = ArgumentCaptor.forClass(AppUser.class);
        ArgumentCaptor<Address> addressCaptor = ArgumentCaptor.forClass(Address.class);
        ArgumentCaptor<ContactDetails> contactCaptor = ArgumentCaptor.forClass(ContactDetails.class);
        verify(userCredentialsRepository).save(credentialsCaptor.capture());
        verify(appUserRepository).save(appUserCaptor.capture());
        verify(addressRepository).save(addressCaptor.capture());
        verify(contactDetailsRepository).save(contactCaptor.capture());
        assertEquals(email, result.userId());
        assertNotNull(result.plainPassword());
        assertEquals(10, result.plainPassword().length());
        assertEquals(email, credentialsCaptor.getValue().getUserId());
        assertEquals(result.plainPassword(), credentialsCaptor.getValue().getPassword());
        assertTrue(credentialsCaptor.getValue().isActive());
        assertEquals(email, appUserCaptor.getValue().getUserId());
        assertEquals(com.example.farmersApp.enums.Roles.USER, appUserCaptor.getValue().getRole());
        assertEquals("Buyer Name", appUserCaptor.getValue().getFullName());
        assertNull(appUserCaptor.getValue().getPanNumber());
        assertEquals(result.plainPassword(), appUserCaptor.getValue().getPassword());
        assertTrue(appUserCaptor.getValue().isActive());
        assertNotNull(appUserCaptor.getValue().getAddressNumber());
        assertTrue(appUserCaptor.getValue().getAddressNumber().startsWith("ADDR-"));
        assertEquals(appUserCaptor.getValue().getAddressNumber(), addressCaptor.getValue().getAddressNumber());
        assertEquals("12 Main Road", addressCaptor.getValue().getLine1());
        assertEquals("Apartment 4", addressCaptor.getValue().getLine2());
        assertEquals("State", addressCaptor.getValue().getState());
        assertEquals("City", addressCaptor.getValue().getCity());
        assertEquals("12345", addressCaptor.getValue().getPincode());
        assertEquals(email, contactCaptor.getValue().getEmailId());
        assertEquals("+15551234567", contactCaptor.getValue().getPhoneNumber());
        assertNull(registration.getPanNumber());
    }
}