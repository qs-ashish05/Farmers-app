package com.example.farmersApp.config;

import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WebMvcConfigTest {

    @Test
    void allowsAllOriginsAndCommonApiMethodsAndHeaders() {
        ExposedCorsRegistry registry = new ExposedCorsRegistry();

        new WebMvcConfig().addCorsMappings(registry);

        CorsConfiguration cors = registry.configurations().get("/**");
        assertEquals(List.of("*"), cors.getAllowedOrigins());
        assertEquals(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD"),
                cors.getAllowedMethods());
        assertEquals(List.of("*"), cors.getAllowedHeaders());
    }

    private static class ExposedCorsRegistry extends CorsRegistry {
        Map<String, CorsConfiguration> configurations() {
            return getCorsConfigurations();
        }
    }
}