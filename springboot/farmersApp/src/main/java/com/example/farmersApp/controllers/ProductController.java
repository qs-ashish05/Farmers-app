package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.ProductImageResponse;
import com.example.farmersApp.dtos.ProductCatalogFiltersResponse;
import com.example.farmersApp.dtos.ProductCatalogResponse;
import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.dtos.ProductResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.mongo.ProductImage;
import com.example.farmersApp.services.ProductService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> create(
            @RequestAttribute("authenticatedUserId") String ownerUserId,
            @RequestPart("product") ProductRequest request,
            MultipartHttpServletRequest multipartRequest) {
        ProductResponse response = productService.createWithImages(ownerUserId, request, collectImages(multipartRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping(value = "/{productId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<List<ProductImageResponse>> addImages(
            @RequestAttribute("authenticatedUserId") String ownerUserId,
            @PathVariable Long productId,
            MultipartHttpServletRequest multipartRequest) {
        return ResponseEntity.ok(productService.addImages(ownerUserId, productId, collectImages(multipartRequest)));
    }

    @PutMapping(value = "/{productId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> update(
            @RequestAttribute("authenticatedUserId") String ownerUserId,
            @PathVariable Long productId,
            @RequestPart("product") ProductRequest request,
            MultipartHttpServletRequest multipartRequest) {
        return ResponseEntity.ok(productService.updateWithImages(
                ownerUserId, productId, request, collectImages(multipartRequest)));
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getProducts(
            @RequestAttribute("authenticatedUserId") String userId,
            @RequestAttribute("authenticatedUserRole") Roles role) {
        List<ProductResponse> products = role == Roles.USER
                ? productService.getCatalogProducts()
                : productService.getProducts(userId);
        return ResponseEntity.ok(products);
    }

    @GetMapping("/catalog")
    public ResponseEntity<List<ProductResponse>> getCatalogProducts() {
        return ResponseEntity.ok(productService.getCatalogProducts());
    }

    @GetMapping("/catalog/search")
    public ResponseEntity<ProductCatalogResponse> searchCatalog(
            @RequestAttribute("authenticatedUserId") String userId,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(name = "type", required = false) String productType,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String pincode,
            @RequestParam(required = false) java.math.BigDecimal minPrice,
            @RequestParam(required = false) java.math.BigDecimal maxPrice,
            @RequestParam(defaultValue = "false") boolean inStock,
            @RequestParam(defaultValue = "false") boolean nearMe,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection) {
        return ResponseEntity.ok(productService.searchCatalog(
                userId, search, category, productType, city, state, pincode,
                minPrice, maxPrice, inStock, nearMe, page, size, sortBy, sortDirection));
    }

    @GetMapping("/catalog/filters")
    public ResponseEntity<ProductCatalogFiltersResponse> getCatalogFilters() {
        return ResponseEntity.ok(productService.getCatalogFilters());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProduct(
            @PathVariable Long productId) {
        return ResponseEntity.ok(productService.getProduct(productId));
    }

    @GetMapping("/{productId}/image")
    public ResponseEntity<byte[]> getImage(
            @PathVariable Long productId) {
        ProductImage image = productService.getProductImage(productId);
        return imageResponse(image);
    }

    @GetMapping("/{productId}/images")
    public ResponseEntity<List<ProductImageResponse>> getImages(@PathVariable Long productId) {
        return ResponseEntity.ok(productService.getProductImages(productId));
    }

    @GetMapping("/{productId}/images/{imageId}")
    public ResponseEntity<byte[]> getImage(
            @PathVariable Long productId,
            @PathVariable String imageId) {
        return imageResponse(productService.getProductImage(productId, imageId));
    }

    private ResponseEntity<byte[]> imageResponse(ProductImage image) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + image.getOriginalFilename() + "\"")
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .body(image.getData().getData());
    }

    private List<MultipartFile> collectImages(MultipartHttpServletRequest multipartRequest) {
        List<MultipartFile> images = new java.util.ArrayList<>();
        for (String partName : List.of("images", "images[]", "image", "image[]")) {
            for (MultipartFile image : multipartRequest.getFiles(partName)) {
                if (!image.isEmpty()) {
                    images.add(image);
                }
            }
        }
        return images;
    }
}