package com.example.farmersApp.services;

import com.example.farmersApp.dtos.ProductImageResponse;
import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.dtos.ProductResponse;
import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.ProductRepository;
import com.example.farmersApp.mongo.ProductImage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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

    @Mock
    private AppUserRepository appUserRepository;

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
        assertEquals("Organic", productCaptor.getValue().getProductType());

        ArgumentCaptor<ProductImage> imageCaptor = ArgumentCaptor.forClass(ProductImage.class);
        verify(mongoTemplate, org.mockito.Mockito.times(2)).save(imageCaptor.capture());
        assertEquals("tomato.jpg", imageCaptor.getAllValues().get(0).getOriginalFilename());
        assertEquals("image/jpeg", imageCaptor.getAllValues().get(0).getContentType());
        assertEquals("27", imageCaptor.getAllValues().get(1).getProductId());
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
        assertEquals(List.of("/api/v1/products/27/images/mongo-image-1"), products.get(0).imageUrls());
        verify(productRepository).findAllByOwnerUserIdOrderByUpdatedAtDesc("123456");
    }

    @Test
    void catalogReturnsProductsFromAllOwnersWithCompleteProductDetails() {
        LocalDateTime createdAt = LocalDateTime.now().minusDays(1);
        LocalDateTime updatedAt = LocalDateTime.now();
        Product product = Product.builder()
                .id(27L)
                .ownerUserId("farmer-123")
                .name("Tomato")
                .description("Fresh produce")
                .category("Vegetables")
                .productType("Organic")
                .price(new BigDecimal("20.00"))
                .quantity(new BigDecimal("10.000"))
                .unit("kg")
                .imageId("mongo-image-1")
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
        Product secondFarmerProduct = Product.builder()
                .id(28L)
                .ownerUserId("farmer-456")
                .name("Potato")
                .category("Vegetables")
                .price(new BigDecimal("15.00"))
                .quantity(new BigDecimal("5.000"))
                .unit("kg")
                .imageId("mongo-image-2")
                .createdAt(createdAt)
                .updatedAt(updatedAt)
                .build();
        when(productRepository.findAllByOrderByUpdatedAtDesc())
                .thenReturn(List.of(product, secondFarmerProduct));

        List<ProductResponse> products = productService.getCatalogProducts();

        assertEquals(2, products.size());
        ProductResponse response = products.get(0);
        assertEquals(27L, response.productId());
        assertEquals("farmer-123", response.ownerUserId());
        assertEquals("Tomato", response.name());
        assertEquals("Fresh produce", response.description());
        assertEquals("Vegetables", response.category());
        assertEquals("Organic", response.productType());
        assertEquals(new BigDecimal("20.00"), response.price());
        assertEquals(new BigDecimal("10.000"), response.quantity());
        assertEquals("kg", response.unit());
        assertEquals("/api/v1/products/27/image", response.imageUrl());
        assertEquals(List.of("/api/v1/products/27/images/mongo-image-1"), response.imageUrls());
        assertEquals(createdAt, response.createdAt());
        assertEquals(updatedAt, response.updatedAt());
        verify(productRepository).findAllByOrderByUpdatedAtDesc();
        verify(productRepository, never()).findAllByOwnerUserIdOrderByUpdatedAtDesc(any());
    }

    @Test
    void searchesCatalogWithFiltersAndReturnsPaginationMetadata() {
        Product product = Product.builder()
                .id(27L)
                .ownerUserId("farmer-123")
                .name("Tomato")
                .category("Vegetables")
                .productType("Organic")
                .price(new BigDecimal("20.00"))
                .quantity(new BigDecimal("10.000"))
                .unit("kg")
                .build();
        Pageable pageable = PageRequest.of(1, 1, Sort.by(Sort.Direction.ASC, "price"));
        when(productRepository.searchCatalog(
                "tomato", "Vegetables", "Organic", "Pune", "Maharashtra", "411001",
                new BigDecimal("10"), new BigDecimal("50"), true, pageable))
                .thenReturn(new PageImpl<>(List.of(product), pageable, 3));

        var result = productService.searchCatalog(
                "buyer-123", "tomato", "Vegetables", "Organic", "Pune", "Maharashtra", "411001",
                new BigDecimal("10"), new BigDecimal("50"), true, false, 1, 1, "price", "asc");

        assertEquals(1, result.products().size());
        assertEquals("Organic", result.products().get(0).productType());
        assertEquals(1, result.page());
        assertEquals(3, result.totalElements());
        assertEquals(3, result.totalPages());
        assertTrue(result.hasNext());
        verify(productRepository).searchCatalog(
                eq("tomato"), eq("Vegetables"), eq("Organic"), eq("Pune"), eq("Maharashtra"), eq("411001"),
                eq(new BigDecimal("10")), eq(new BigDecimal("50")), eq(true), eq(pageable));
    }

    @Test
    void nearMeUsesTheAuthenticatedUsersSavedCityAndState() {
        AppUser buyer = AppUser.builder()
                .userId("buyer-123")
                .address(Address.builder().city("Pune").state("Maharashtra").build())
                .build();
        when(appUserRepository.findById("buyer-123")).thenReturn(Optional.of(buyer));
        when(productRepository.searchCatalog(
                isNull(), isNull(), isNull(), eq("Pune"), eq("Maharashtra"), isNull(),
                isNull(), isNull(), eq(false), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        productService.searchCatalog(
                "buyer-123", null, null, null, null, null, null,
                null, null, false, true, 0, 20, "updatedAt", "desc");

        verify(productRepository).searchCatalog(
                isNull(), isNull(), isNull(), eq("Pune"), eq("Maharashtra"), isNull(),
                isNull(), isNull(), eq(false), any(Pageable.class));
    }

    @Test
    void rejectsInvalidPriceRangeBeforeQueryingCatalog() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> productService.searchCatalog(
                        "buyer-123", null, null, null, null, null, null,
                        new BigDecimal("30"), new BigDecimal("10"), false, false,
                        0, 20, "updatedAt", "desc"));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verifyNoInteractions(productRepository);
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
    void createsProductWithMultipleImagesAndReturnsAllImageUrls() {
        List<ProductImage> storedImages = new ArrayList<>();
        AtomicInteger imageNumber = new AtomicInteger();
        when(mongoTemplate.save(any(ProductImage.class))).thenAnswer(invocation -> {
            ProductImage image = invocation.getArgument(0);
            if (image.getId() == null) {
                image.setId("mongo-image-" + imageNumber.incrementAndGet());
            }
            storedImages.removeIf(stored -> stored.getId().equals(image.getId()));
            storedImages.add(image);
            return image;
        });
        when(mongoTemplate.find(any(Query.class), eq(ProductImage.class)))
                .thenAnswer(invocation -> new ArrayList<>(storedImages));
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            product.setId(28L);
            product.setCreatedAt(LocalDateTime.now());
            product.setUpdatedAt(product.getCreatedAt());
            return product;
        });

        ProductResponse response = productService.createWithImages(
                "123456", productRequest("Tomato"), List.of(jpegImage("tomato-front.jpg"), jpegImage("tomato-side.jpg")));

        assertEquals(2, response.imageUrls().size());
        assertEquals("/api/v1/products/28/images/mongo-image-1", response.imageUrls().get(0));
        assertEquals("/api/v1/products/28/images/mongo-image-2", response.imageUrls().get(1));
        assertEquals("28", storedImages.get(0).getProductId());
        assertEquals(0, storedImages.get(0).getDisplayOrder());
        assertEquals(1, storedImages.get(1).getDisplayOrder());
    }

    @Test
    void appendsImagesAndAllowsAnotherAuthenticatedUserToReadEveryImage() {
        Product product = Product.builder()
                .id(27L)
                .ownerUserId("farmer-123")
                .imageId("mongo-image-1")
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
        ProductImage firstImage = productImage("mongo-image-1", "27", 0, "front.jpg");
        when(productRepository.findByIdAndOwnerUserId(27L, "farmer-123")).thenReturn(Optional.of(product));
        when(productRepository.findById(27L)).thenReturn(Optional.of(product));
        List<ProductImage> storedImages = new ArrayList<>(List.of(firstImage));
        when(mongoTemplate.find(any(Query.class), eq(ProductImage.class)))
                .thenAnswer(invocation -> new ArrayList<>(storedImages));
        when(mongoTemplate.save(any(ProductImage.class))).thenAnswer(invocation -> {
            ProductImage image = invocation.getArgument(0);
            image.setId("mongo-image-2");
            storedImages.removeIf(stored -> stored.getId().equals(image.getId()));
            storedImages.add(image);
            return image;
        });

        List<ProductImageResponse> addedImages = productService.addImages(
                "farmer-123", 27L, List.of(jpegImage("side.jpg")));
        List<ProductImageResponse> buyerVisibleImages = productService.getProductImages(27L);

        assertEquals(2, addedImages.size());
        assertEquals(2, buyerVisibleImages.size());
        assertEquals("/api/v1/products/27/images/mongo-image-1", buyerVisibleImages.get(0).imageUrl());
        assertEquals("/api/v1/products/27/images/mongo-image-2", buyerVisibleImages.get(1).imageUrl());
        verify(productRepository).findById(27L);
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
        return new ProductRequest(name, "Fresh produce", "Vegetables", "Organic", new BigDecimal("20.00"),
                new BigDecimal("10.000"), "kg");
    }

    private MockMultipartFile jpegImage(String filename) {
        return new MockMultipartFile("image", filename, "image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0});
    }

    private ProductImage productImage(String id, String productId, int displayOrder, String filename) {
        return ProductImage.builder()
                .id(id)
                .productId(productId)
                .displayOrder(displayOrder)
                .originalFilename(filename)
                .contentType("image/jpeg")
                .data(new org.bson.types.Binary(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}))
                .build();
    }
}