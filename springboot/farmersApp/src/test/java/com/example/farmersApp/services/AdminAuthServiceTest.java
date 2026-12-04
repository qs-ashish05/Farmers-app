package com.example.farmersApp.services;

import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.dtos.PasswordChangeResponse;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.UserCredentials;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.UserCredentialsRepository;
import com.example.farmersApp.repositories.RequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminAuthServiceTest {

    @Mock
    private UserCredentialsRepository userCredentialsRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @Mock
    private AdminSessionService adminSessionService;

    @Mock
    private RequestRepository requestRepository;

    @InjectMocks
    private AdminAuthService adminAuthService;

    @Test
    void acceptsPlainTextCredentialWithoutRehashingItOnLogin() {
        UserCredentials credentials = UserCredentials.builder()
                .userId("123456")
                .password("temporary-password")
                .role(Roles.FARMER)
                .isActive(true)
                .build();
        when(userCredentialsRepository.findById("123456")).thenReturn(Optional.of(credentials));
        when(adminSessionService.createSession("123456", Roles.FARMER)).thenReturn("session-token");

        var response = adminAuthService.login("123456", "temporary-password");

        assertTrue(response.isSuccess());
        assertNotNull(response.getToken());
        assertEquals("temporary-password", credentials.getPassword());
        verify(userCredentialsRepository, never()).save(credentials);
        verifyNoInteractions(appUserRepository);
    }

    @Test
    void allowsActiveUserCredentialsToLogInWithoutAdminProvisioning() {
        UserCredentials credentials = UserCredentials.builder()
                .userId("buyer@example.com")
                .password("temporary-password")
                .role(Roles.USER)
                .isActive(true)
                .build();
        when(userCredentialsRepository.findById("buyer@example.com")).thenReturn(Optional.of(credentials));
        when(adminSessionService.createSession("buyer@example.com", Roles.USER)).thenReturn("user-session-token");

        var response = adminAuthService.login("buyer@example.com", "temporary-password");

        assertTrue(response.isSuccess());
        assertEquals("buyer@example.com", response.getUserId());
        assertEquals(Roles.USER.name(), response.getRole());
        assertEquals("user-session-token", response.getToken());
        verify(adminSessionService).createSession("buyer@example.com", Roles.USER);
    }

    @Test
    void changesPasswordForAuthenticatedUserAndUpdatesMasterRecords() {
        UserCredentials credentials = UserCredentials.builder()
                .userId("123456")
                .password("old-password")
                .role(Roles.FARMER)
                .isActive(true)
                .build();
        AppUser appUser = AppUser.builder()
                .userId("123456")
                .role(Roles.FARMER)
                .password(credentials.getPassword())
                .isActive(true)
                .build();
        when(userCredentialsRepository.findById("123456")).thenReturn(Optional.of(credentials));
        when(appUserRepository.findById("123456")).thenReturn(Optional.of(appUser));

        PasswordChangeResponse response = adminAuthService.changePassword("123456", "old-password", "new-password");

        assertTrue(response.success());
        assertEquals("new-password", credentials.getPassword());
        assertEquals("new-password", appUser.getPassword());
        verify(userCredentialsRepository).save(credentials);
        verify(appUserRepository).save(appUser);
    }

    @Test
    void rejectsPasswordChangeWhenCurrentPasswordIsIncorrect() {
        UserCredentials credentials = UserCredentials.builder()
                .userId("123456")
                .password("old-password")
                .role(Roles.FARMER)
                .isActive(true)
                .build();
        when(userCredentialsRepository.findById("123456")).thenReturn(Optional.of(credentials));

        PasswordChangeResponse response = adminAuthService.changePassword("123456", "wrong-password", "new-password");

        assertFalse(response.success());
        assertEquals("old-password", credentials.getPassword());
        org.mockito.Mockito.verifyNoInteractions(appUserRepository);
    }

    @Test
    void returnsFarmerNameAndPanForProfile() {
        AppUser appUser = AppUser.builder()
                .userId("123456")
                .role(Roles.FARMER)
                .panNumber("ABCDE1234F")
                .isActive(true)
                .build();
        Registration registration = Registration.builder()
                .firstName("Asha")
                .LastName("Kumar")
                .panNumber("ABCDE1234F")
                .build();
        when(appUserRepository.findById("123456")).thenReturn(Optional.of(appUser));
        when(requestRepository.findFirstByPanNumberIgnoreCaseOrderByRequesIdDesc("ABCDE1234F"))
                .thenReturn(Optional.of(registration));

        var profile = adminAuthService.getFarmerProfile("123456");

        assertTrue(profile.isPresent());
        assertEquals("Asha Kumar", profile.get().fullName());
        assertEquals("ABCDE1234F", profile.get().panNumber());
    }

    @Test
    void doesNotReturnProfileForNonFarmerAccounts() {
        AppUser appUser = AppUser.builder()
                .userId("123456")
                .role(Roles.ADMIN)
                .panNumber("ABCDE1234F")
                .isActive(true)
                .build();
        when(appUserRepository.findById("123456")).thenReturn(Optional.of(appUser));

        assertTrue(adminAuthService.getFarmerProfile("123456").isEmpty());
        org.mockito.Mockito.verifyNoInteractions(requestRepository);
    }
}