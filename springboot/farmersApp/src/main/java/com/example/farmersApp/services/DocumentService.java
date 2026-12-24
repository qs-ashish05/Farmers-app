package com.example.farmersApp.services;

import com.example.farmersApp.mongo.DocumentFile;
import org.bson.types.Binary;
import org.bson.types.ObjectId;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.Date;
import java.util.List;
import java.util.Optional;

@Service
public class DocumentService {

    private static final long MAX_FILE_SIZE = 3 * 1024 * 1024; // 3 MB
    private static final String ALLOWED_CONTENT_TYPE = "application/pdf";

    @Autowired
    private MongoTemplate mongoTemplate;

    public String saveDocument(MultipartFile file, String requestId, String type) {
        validateFile(file);

        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (Exception e) {
            throw new RuntimeException("Failed to read file content", e);
        }

        // Store with standardized filename: {requestId}_{type}.pdf
        String storedFilename = requestId + "_" + type + ".pdf";

        DocumentFile documentFile = DocumentFile.builder()
                .requestId(String.valueOf(requestId))
                .type(type)
                .originalFilename(storedFilename)
                .contentType("application/pdf")
                .size(file.getSize())
                .data(new Binary(fileBytes))
                .uploadedAt(new Date())
                .build();

        DocumentFile saved = mongoTemplate.save(documentFile);
        return saved.getId();
    }

    public Optional<DocumentFile> getDocumentById(String documentId) {
        DocumentFile doc = mongoTemplate.findById(new ObjectId(documentId), DocumentFile.class);
        return Optional.ofNullable(doc);
    }

    /**
     * Find documents by request ID and type ("PAN" or "BANK").
     */
    public List<DocumentFile> getDocumentsByRequestIdAndType(String requestId, String type) {
        Query query = Query.query(Criteria.where("requestId").is(requestId)
                .and("type").is(type));
        return mongoTemplate.find(query, DocumentFile.class);
    }

    public void updateDocumentRequestId(String documentId, String requestId) {
        Optional<DocumentFile> existing = getDocumentById(documentId);
        existing.ifPresent(doc -> {
            doc.setRequestId(requestId);
            // Update the stored filename to reflect the new request ID
            String storedFilename = requestId + "_" + doc.getType() + ".pdf";
            doc.setOriginalFilename(storedFilename);
            mongoTemplate.save(doc);
        });
    }

    public void deleteDocumentsByRequestId(String requestId) {
        Query query = Query.query(Criteria.where("requestId").is(requestId));
        mongoTemplate.remove(query, DocumentFile.class);
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File must not be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size must not exceed 3 MB");
        }

        if (file.getContentType() != null && !ALLOWED_CONTENT_TYPE.equals(file.getContentType())) {
            // Some browsers/servers may not send content type, so check file extension as fallback
            String filename = file.getOriginalFilename();
            if (filename == null || !filename.toLowerCase().endsWith(".pdf")) {
                throw new IllegalArgumentException("Only PDF files are allowed");
            }
        }
    }
}
