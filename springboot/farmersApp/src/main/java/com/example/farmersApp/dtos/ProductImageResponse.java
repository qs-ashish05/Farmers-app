package com.example.farmersApp.dtos;

public record ProductImageResponse(
        String imageId,
        String imageUrl,
        String originalFilename,
        String contentType) {
}