package com.example.farmersApp.services;

import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.dtos.ProductResponse;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.ProductRepository;
import com.example.farmersApp.mongo.ProductImage;
import org.bson.types.Binary;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ProductService {

    private static final long MAX_IMAGE_SIZE = 3 * 1024 * 1024;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final ProductRepository productRepository;
    private final MongoTemplate mongoTemplate;

    public ProductService(ProductRepository productRepository, MongoTemplate mongoTemplate) {
        this.productRepository = productRepository;
        this.mongoTemplate = mongoTemplate;
    }

    public ProductResponse create(String ownerUserId, ProductRequest request, MultipartFile image) {
        validateRequest(request);
        ProductImage savedImage = saveImage(ownerUserId, image);
        try {
            Product product = new Product();
            product.setOwnerUserId(ownerUserId);
            applyDetails(product, request);
            product.setImageId(savedImage.getId());
            return toResponse(productRepository.save(product));
        } catch (RuntimeException ex) {
            deleteImage(savedImage.getId());
            throw ex;
        }
    }

    public ProductResponse update(String ownerUserId, Long productId, ProductRequest request, MultipartFile image) {
        validateRequest(request);
        Product product = findOwnedProduct(ownerUserId, productId);
        String oldImageId = product.getImageId();
        ProductImage savedImage = image == null || image.isEmpty() ? null : saveImage(ownerUserId, image);
        ProductResponse response;

        try {
            applyDetails(product, request);
            if (savedImage != null) {
                product.setImageId(savedImage.getId());
            }
            response = toResponse(productRepository.save(product));
        } catch (RuntimeException ex) {
            if (savedImage != null) {
                deleteImage(savedImage.getId());
            }
            throw ex;
        }

        if (savedImage != null && oldImageId != null && !oldImageId.equals(savedImage.getId())) {
            deleteImage(oldImageId);
        }
        return response;
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<ProductResponse> getProducts(String ownerUserId) {
        return productRepository.findAllByOwnerUserIdOrderByUpdatedAtDesc(ownerUserId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductResponse getProduct(String ownerUserId, Long productId) {
        return toResponse(findOwnedProduct(ownerUserId, productId));
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductImage getProductImage(String ownerUserId, Long productId) {
        Product product = findOwnedProduct(ownerUserId, productId);
        ProductImage image = mongoTemplate.findById(product.getImageId(), ProductImage.class);
        if (image == null || image.getData() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product image not found.");
        }
        return image;
    }

    private Product findOwnedProduct(String ownerUserId, Long productId) {
        return productRepository.findByIdAndOwnerUserId(productId, ownerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private ProductImage saveImage(String ownerUserId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A product image is required.");
        }
        if (file.getSize() > MAX_IMAGE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Product image must not exceed 3 MB.");
        }

        String contentType = file.getContentType() == null
                ? ""
                : file.getContentType().toLowerCase(Locale.ROOT).trim();
        if (!ALLOWED_IMAGE_TYPES.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only JPEG, PNG, and WebP product images are supported.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read the product image.", ex);
        }
        if (!matchesImageSignature(contentType, bytes)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The uploaded file is not a valid supported image.");
        }

        return mongoTemplate.save(ProductImage.builder()
                .originalFilename(safeFilename(file.getOriginalFilename()))
                .contentType(contentType)
                .size(bytes.length)
                .data(new Binary(bytes))
                .uploadedBy(ownerUserId)
                .uploadedAt(Instant.now())
                .build());
    }

    private boolean matchesImageSignature(String contentType, byte[] bytes) {
        if ("image/jpeg".equals(contentType)) {
            return bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8
                    && (bytes[2] & 0xFF) == 0xFF;
        }
        if ("image/png".equals(contentType)) {
            byte[] signature = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
            if (bytes.length < signature.length) {
                return false;
            }
            for (int i = 0; i < signature.length; i++) {
                if (bytes[i] != signature[i]) {
                    return false;
                }
            }
            return true;
        }
        return "image/webp".equals(contentType) && bytes.length >= 12
                && new String(bytes, 0, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("RIFF")
                && new String(bytes, 8, 4, java.nio.charset.StandardCharsets.US_ASCII).equals("WEBP");
    }

    private String safeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "product-image";
        }
        String normalizedFilename = filename.replace('\\', '/');
        String name = normalizedFilename.substring(normalizedFilename.lastIndexOf('/') + 1);
        return name.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    private void deleteImage(String imageId) {
        if (imageId != null) {
            mongoTemplate.remove(Query.query(Criteria.where("_id").is(imageId)), ProductImage.class);
        }
    }

    private void validateRequest(ProductRequest request) {
        if (request == null
                || request.name() == null || request.name().isBlank() || request.name().trim().length() > 120
                || request.category() == null || request.category().isBlank() || request.category().trim().length() > 100
                || request.unit() == null || request.unit().isBlank() || request.unit().trim().length() > 32
                || request.description() != null && request.description().length() > 2000
                || request.price() == null || request.price().signum() <= 0
                || request.quantity() == null || request.quantity().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Product name, category, price, positive quantity, and unit are required; text fields must fit their limits.");
        }
    }

    private void applyDetails(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(request.description() == null ? null : request.description().trim());
        product.setCategory(request.category().trim());
        product.setPrice(request.price());
        product.setQuantity(request.quantity());
        product.setUnit(request.unit().trim());
    }

    private ProductResponse toResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getOwnerUserId(),
                product.getName(),
                product.getDescription(),
                product.getCategory(),
                product.getPrice(),
                product.getQuantity(),
                product.getUnit(),
                "/api/v1/products/" + product.getId() + "/image",
                product.getCreatedAt(),
                product.getUpdatedAt());
    }
}