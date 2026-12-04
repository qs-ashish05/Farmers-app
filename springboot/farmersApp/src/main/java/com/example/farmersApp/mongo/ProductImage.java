package com.example.farmersApp.mongo;

import lombok.*;
import org.bson.types.Binary;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document(collection = "product_images")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductImage {

    @Id
    private String id;

    private String originalFilename;
    private String contentType;
    private long size;
    private Binary data;
    private String uploadedBy;
    private Instant uploadedAt;
    private String productId;
    private int displayOrder;
}