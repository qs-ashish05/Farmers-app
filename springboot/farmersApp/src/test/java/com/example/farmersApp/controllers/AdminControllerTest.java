package com.example.farmersApp.controllers;

import com.example.farmersApp.mongo.DocumentFile;
import com.example.farmersApp.services.DocumentService;
import org.bson.types.Binary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminControllerTest {

    @Mock
    private DocumentService documentService;

    @InjectMocks
    private AdminController adminController;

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