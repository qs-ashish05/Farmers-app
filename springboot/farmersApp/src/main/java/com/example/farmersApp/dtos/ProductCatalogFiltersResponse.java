package com.example.farmersApp.dtos;

import java.util.List;

public record ProductCatalogFiltersResponse(
        List<String> categories,
        List<String> productTypes,
        List<String> cities,
        List<String> states) {
}