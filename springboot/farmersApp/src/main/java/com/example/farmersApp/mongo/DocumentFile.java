package com.example.farmersApp.mongo;

import lombok.*;
import org.bson.types.Binary;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

@Document(collection = "documents")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentFile {

    @Id
    private String id;

    private String requestId;

    private String type; // "PAN" or "BANK"

    private String originalFilename;

    private String contentType;

    private long size;

    private Binary data;

    private Date uploadedAt;
}
