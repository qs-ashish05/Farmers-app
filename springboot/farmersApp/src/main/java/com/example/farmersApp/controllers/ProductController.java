package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.dtos.ProductResponse;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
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
            @RequestPart("image") MultipartFile image) {
        ProductResponse response = productService.create(ownerUserId, request, image);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping(value = "/{productId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProductResponse> update(
            @RequestAttribute("authenticatedUserId") String ownerUserId,
            @PathVariable Long productId,
            @RequestPart("product") ProductRequest request,
            @RequestPart(value = "image", required = false) MultipartFile image) {
        return ResponseEntity.ok(productService.update(ownerUserId, productId, request, image));
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getProducts(
            @RequestAttribute("authenticatedUserId") String ownerUserId) {
        return ResponseEntity.ok(productService.getProducts(ownerUserId));
    }

    @GetMapping("/{productId}")
    public ResponseEntity<ProductResponse> getProduct(
            @RequestAttribute("authenticatedUserId") String ownerUserId,
            @PathVariable Long productId) {
        return ResponseEntity.ok(productService.getProduct(ownerUserId, productId));
    }

    @GetMapping("/{productId}/image")
    public ResponseEntity<byte[]> getImage(
            @RequestAttribute("authenticatedUserId") String ownerUserId,
            @PathVariable Long productId) {
        ProductImage image = productService.getProductImage(ownerUserId, productId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + image.getOriginalFilename() + "\"")
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .body(image.getData().getData());
    }
}