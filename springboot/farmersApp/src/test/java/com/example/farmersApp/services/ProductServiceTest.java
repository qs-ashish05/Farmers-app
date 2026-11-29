package com.example.farmersApp.services;

import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.dtos.ProductResponse;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.ProductRepository;
import com.example.farmersApp.mongo.ProductImage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @InjectMocks
    private ProductService productService;

    @Test
    void createsMasterDatabaseProductWithImageInMongoCollection() {
        when(mongoTemplate.save(any(ProductImage.class))).thenAnswer(invocation -> {
            ProductImage image = invocation.getArgument(0);
            image.setId("mongo-image-1");
            return image;
        });
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(27L);
            product.setCreatedAt(LocalDateTime.now());
            product.setUpdatedAt(product.getCreatedAt());
            return product;
        });

        ProductResponse response = productService.create(
                "123456", productRequest("Tomato"), jpegImage("C:\\uploads\\tomato.jpg"));

        assertEquals(27L, response.productId());
        assertEquals("Tomato", response.name());
        assertEquals("/api/v1/products/27/image", response.imageUrl());
        ArgumentCaptor<Product> productCaptor = ArgumentCaptor.forClass(Product.class);
        verify(productRepository).save(productCaptor.capture());
        assertEquals("123456", productCaptor.getValue().getOwnerUserId());
        assertEquals("mongo-image-1", productCaptor.getValue().getImageId());

        ArgumentCaptor<ProductImage> imageCaptor = ArgumentCaptor.forClass(ProductImage.class);
        verify(mongoTemplate).save(imageCaptor.capture());
        assertEquals("tomato.jpg", imageCaptor.getValue().getOriginalFilename());
        assertEquals("image/jpeg", imageCaptor.getValue().getContentType());
    }

    @Test
    void listsOnlyProductsReturnedForAuthenticatedOwner() {
        LocalDateTime createdAt = LocalDateTime.now();
        Product product = Product.builder()
                .id(27L)
                .ownerUserId("123456")
                .name("Tomato")
                .description("Fresh produce")
                .category("Vegetables")
                .price(new BigDecimal("20.00"))
                .quantity(new BigDecimal("10.000"))
                .unit("kg")
                .imageId("mongo-image-1")
                .createdAt(createdAt)
                .updatedAt(createdAt)
                .build();
        when(productRepository.findAllByOwnerUserIdOrderByUpdatedAtDesc("123456"))
                .thenReturn(List.of(product));

        List<ProductResponse> products = productService.getProducts("123456");

        assertEquals(1, products.size());
        assertEquals(27L, products.get(0).productId());
        assertEquals("123456", products.get(0).ownerUserId());
        assertEquals("Tomato", products.get(0).name());
        assertEquals("/api/v1/products/27/image", products.get(0).imageUrl());
        verify(productRepository).findAllByOwnerUserIdOrderByUpdatedAtDesc("123456");
    }

    @Test
    void updatesProductImageAndDeletesReplacedImage() {
        Product product = Product.builder()
                .id(27L)
                .ownerUserId("123456")
                .imageId("old-image")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        when(productRepository.findByIdAndOwnerUserId(27L, "123456")).thenReturn(Optional.of(product));
        when(mongoTemplate.save(any(ProductImage.class))).thenAnswer(invocation -> {
            ProductImage image = invocation.getArgument(0);
            image.setId("new-image");
            return image;
        });
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProductResponse response = productService.update(
                "123456", 27L, productRequest("Updated Tomato"), jpegImage("tomato-new.jpg"));

        assertEquals("Updated Tomato", response.name());
        assertEquals("new-image", product.getImageId());
        verify(mongoTemplate).remove(any(Query.class), eq(ProductImage.class));
    }

    @Test
    void hidesProductsOwnedByAnotherUser() {
        when(productRepository.findByIdAndOwnerUserId(27L, "other-user")).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> productService.update("other-user", 27L, productRequest("Tomato"), null));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(productRepository, never()).save(any(Product.class));
        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void rejectsImageWithMismatchedContent() {
        MockMultipartFile invalidImage = new MockMultipartFile("image", "not-image.jpg", "image/jpeg", new byte[]{1, 2, 3});

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> productService.create("123456", productRequest("Tomato"), invalidImage));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertTrue(exception.getReason().contains("not a valid supported image"));
        verifyNoInteractions(mongoTemplate, productRepository);
    }

    private ProductRequest productRequest(String name) {
        return new ProductRequest(name, "Fresh produce", "Vegetables", new BigDecimal("20.00"),
                new BigDecimal("10.000"), "kg");
    }

    private MockMultipartFile jpegImage(String filename) {
        return new MockMultipartFile("image", filename, "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
    }
}