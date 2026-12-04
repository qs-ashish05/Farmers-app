package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.services.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class ProductControllerTest {

    @Mock
    private ProductService productService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ProductController(productService)).build();
    }

    @Test
    void createPassesAllRepeatedMultipartImageFieldsToService() throws Exception {
        MockMultipartFile product = new MockMultipartFile(
                "product", "", "application/json", "{}".getBytes());
        MockMultipartFile front = imagePart("images", "front.jpg");
        MockMultipartFile side = imagePart("images", "side.jpg");
        MockMultipartFile detail = imagePart("images[]", "detail.jpg");

        mockMvc.perform(multipart("/api/v1/products")
                        .file(product)
                        .file(front)
                        .file(side)
                        .file(detail)
                        .requestAttr("authenticatedUserId", "farmer-123"))
                .andExpect(status().isCreated());

        ArgumentCaptor<List<MultipartFile>> imagesCaptor = ArgumentCaptor.forClass(List.class);
        verify(productService).createWithImages(eq("farmer-123"), any(ProductRequest.class), imagesCaptor.capture());
        assertEquals(List.of("front.jpg", "side.jpg", "detail.jpg"),
                imagesCaptor.getValue().stream().map(MultipartFile::getOriginalFilename).toList());
    }

    @Test
    void catalogSearchPassesFiltersAndAuthenticatedUserToService() throws Exception {
        mockMvc.perform(get("/api/v1/products/catalog/search")
                        .requestAttr("authenticatedUserId", "buyer-123")
                        .param("search", "tomato")
                        .param("category", "Vegetables")
                        .param("type", "Organic")
                        .param("city", "Pune")
                        .param("minPrice", "5")
                        .param("inStock", "true")
                        .param("page", "1")
                        .param("size", "10")
                        .param("sortBy", "price")
                        .param("sortDirection", "asc"))
                .andExpect(status().isOk());

        verify(productService).searchCatalog(
                eq("buyer-123"), eq("tomato"), eq("Vegetables"), eq("Organic"), eq("Pune"),
                eq(null), eq(null), eq(new java.math.BigDecimal("5")), eq(null), eq(true), eq(false),
                eq(1), eq(10), eq("price"), eq("asc"));
    }

    @Test
    void userProductListReturnsAllCatalogProducts() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .requestAttr("authenticatedUserId", "buyer-123")
                        .requestAttr("authenticatedUserRole", Roles.USER))
                .andExpect(status().isOk());

        verify(productService).getCatalogProducts();
    }

    @Test
    void farmerProductListRemainsScopedToAuthenticatedOwner() throws Exception {
        mockMvc.perform(get("/api/v1/products")
                        .requestAttr("authenticatedUserId", "farmer-123")
                        .requestAttr("authenticatedUserRole", Roles.FARMER))
                .andExpect(status().isOk());

        verify(productService).getProducts("farmer-123");
    }

    private MockMultipartFile imagePart(String name, String filename) {
        return new MockMultipartFile(name, filename, "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
    }
}