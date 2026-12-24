package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.AdminLoginRequest;
import com.example.farmersApp.dtos.AdminLoginResponse;
import com.example.farmersApp.mongo.DocumentFile;
import com.example.farmersApp.services.AdminAuthService;
import com.example.farmersApp.services.DocumentService;
import org.bson.types.Binary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private AdminAuthService adminAuthService;

    @Mock
    private DocumentService documentService;

    @InjectMocks
    private AdminController adminController;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(adminController).build();
    }

    @Test
    void frontendLoginRouteAcceptsFarmerIdAndBuyerEmail() throws Exception {
        when(adminAuthService.login(any(AdminLoginRequest.class)))
                .thenReturn(AdminLoginResponse.builder()
                        .success(true)
                        .message("Login successful.")
                        .token("session-token")
                        .userId("user-id")
                        .role("FARMER")
                        .build());

        mockMvc.perform(post("/api/v1/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"123456\",\"password\":\"farmer-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(post("/api/v1/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"buyer@example.com\",\"password\":\"buyer-password\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        ArgumentCaptor<AdminLoginRequest> requestCaptor = ArgumentCaptor.forClass(AdminLoginRequest.class);
        verify(adminAuthService, times(2)).login(requestCaptor.capture());
        assertEquals(List.of("123456", "buyer@example.com"), requestCaptor.getAllValues().stream()
                .map(AdminLoginRequest::getUsername)
                .toList());
        assertEquals(List.of("farmer-password", "buyer-password"), requestCaptor.getAllValues().stream()
                .map(AdminLoginRequest::getPassword)
                .toList());
    }

    @Test
    void bankDocumentIsReturnedAsInlinePdfForPreview() {
        byte[] pdfBytes = {1, 2, 3, 4};
        DocumentFile document = DocumentFile.builder()
                .originalFilename("17_BANK.pdf")
                .data(new Binary(pdfBytes))
                .build();
        when(documentService.getDocumentsByRequestIdAndType("17", "BANK"))
                .thenReturn(List.of(document));

        var response = adminController.downloadDocument(17L, "bank");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PDF, response.getHeaders().getContentType());
        assertTrue(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION).startsWith("inline;"));
        assertArrayEquals(pdfBytes, response.getBody());
        verify(documentService).getDocumentsByRequestIdAndType("17", "BANK");
    }

    @Test
    void rejectsUnsupportedDocumentType() {
        var response = adminController.downloadDocument(17L, "OTHER");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        verifyNoInteractions(documentService);
    }
}