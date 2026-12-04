package com.example.farmersApp.dtos;

import java.util.List;

public record ProductCatalogResponse(
        List<ProductResponse> products,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean hasNext) {
}