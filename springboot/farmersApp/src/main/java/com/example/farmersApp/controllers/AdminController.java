package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.*;
import com.example.farmersApp.mongo.DocumentFile;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.AdminAuthService;
import com.example.farmersApp.services.AdminRequestService;
import com.example.farmersApp.services.DocumentService;
import com.example.farmersApp.services.RequestService;
import org.bson.types.Binary;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    @Autowired
    private AdminAuthService adminAuthService;

    @Autowired
    private AdminRequestService adminRequestService;

    @Autowired
    private RequestService requestService;

    @Autowired
    private DocumentService documentService;

    @PostMapping("/login")
    public ResponseEntity<AdminLoginResponse> login(@RequestBody AdminLoginRequest request) {
        AdminLoginResponse response = adminAuthService.login(request);
        HttpStatus status = response.isSuccess() ? HttpStatus.OK : HttpStatus.UNAUTHORIZED;
        return new ResponseEntity<>(response, status);
    }

    @PostMapping("/requests/decision")
    public ResponseEntity<RequestDecisionResponse> decide(@RequestBody RequestDecisionDto decision) {
        RequestDecisionResponse response = adminRequestService.decide(decision);
        HttpStatus status = response.isSuccess() ? HttpStatus.OK : HttpStatus.BAD_REQUEST;
        return new ResponseEntity<>(response, status);
    }

    @GetMapping("/requests/pending")
    public ResponseEntity<List<Registration>> pendingVerifiedRequests() {
        return ResponseEntity.ok(requestService.getPendingRequests());
    }

    /**
     * Download a document (PAN or BANK) by request ID.
     * Endpoint: GET /api/v1/admin/documents/{requestId}/{type}
     * type: "PAN" or "BANK"
     */
    @GetMapping("/documents/{requestId}/{type}")
    public ResponseEntity<byte[]> downloadDocument(@PathVariable Long requestId, @PathVariable String type) {
        String normalizedType = type == null ? "" : type.toUpperCase(Locale.ROOT);
        if (!"PAN".equals(normalizedType) && !"BANK".equals(normalizedType)) {
            return ResponseEntity.badRequest().build();
        }

        List<DocumentFile> documents = documentService.getDocumentsByRequestIdAndType(
                String.valueOf(requestId), normalizedType
        );

        if (documents.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        DocumentFile doc = documents.get(0);
        Binary binary = doc.getData();
        if (binary == null || binary.getData() == null || binary.getData().length == 0) {
            return ResponseEntity.notFound().build();
        }

        String filename = doc.getOriginalFilename();
        if (filename == null || filename.isEmpty()) {
            filename = requestId + "_" + normalizedType + ".pdf";
        }

        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(filename).build().toString())
                .body(binary.getData());
    }
}
