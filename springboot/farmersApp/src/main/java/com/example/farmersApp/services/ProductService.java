package com.example.farmersApp.services;

import com.example.farmersApp.dtos.ProductImageResponse;
import com.example.farmersApp.dtos.ProductCatalogFiltersResponse;
import com.example.farmersApp.dtos.ProductCatalogResponse;
import com.example.farmersApp.dtos.ProductRequest;
import com.example.farmersApp.dtos.ProductResponse;
import com.example.farmersApp.master.models.Address;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.ProductRepository;
import com.example.farmersApp.mongo.ProductImage;
import org.bson.types.Binary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class ProductService {

    private static final long MAX_IMAGE_SIZE = 3 * 1024 * 1024;
    private static final int MAX_IMAGES_PER_PRODUCT = 10;
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of("image/jpeg", "image/png", "image/webp");

    private final ProductRepository productRepository;
    private final MongoTemplate mongoTemplate;
    private final AppUserRepository appUserRepository;

    public ProductService(
            ProductRepository productRepository,
            MongoTemplate mongoTemplate,
            AppUserRepository appUserRepository) {
        this.productRepository = productRepository;
        this.mongoTemplate = mongoTemplate;
        this.appUserRepository = appUserRepository;
    }

    public ProductResponse create(String ownerUserId, ProductRequest request, MultipartFile image) {
        return createWithImages(ownerUserId, request, image == null ? List.of() : List.of(image));
    }

    public ProductResponse createWithImages(String ownerUserId, ProductRequest request, List<MultipartFile> images) {
        validateRequest(request);
        List<ProductImage> savedImages = saveImages(ownerUserId, images);
        Product product = new Product();
        product.setOwnerUserId(ownerUserId);
        applyDetails(product, request);
        product.setImageId(savedImages.get(0).getId());
        try {
            product = productRepository.save(product);
            associateImages(savedImages, product.getId(), 0);
        } catch (RuntimeException ex) {
            if (product.getId() != null) {
                productRepository.delete(product);
            }
            deleteImages(savedImages);
            throw ex;
        }
        return toResponse(product);
    }

    public ProductResponse update(String ownerUserId, Long productId, ProductRequest request, MultipartFile image) {
        return updateWithImages(ownerUserId, productId, request,
                image == null || image.isEmpty() ? List.of() : List.of(image));
    }

    public ProductResponse updateWithImages(
            String ownerUserId, Long productId, ProductRequest request, List<MultipartFile> images) {
        validateRequest(request);
        Product product = findOwnedProduct(ownerUserId, productId);
        String previousPrimaryImageId = product.getImageId();
        List<ProductImage> previousImages = imagesForProduct(product);
        List<ProductImage> replacementImages = images == null || images.isEmpty()
                ? List.of()
                : saveImages(ownerUserId, images);

        try {
            if (!replacementImages.isEmpty()) {
                associateImages(replacementImages, product.getId(), 0);
                product.setImageId(replacementImages.get(0).getId());
            }
            applyDetails(product, request);
            product = productRepository.save(product);
        } catch (RuntimeException ex) {
            deleteImages(replacementImages);
            throw ex;
        }

        if (!replacementImages.isEmpty()) {
            deleteImages(previousImages);
            if (previousPrimaryImageId != null
                    && previousImages.stream().noneMatch(image -> previousPrimaryImageId.equals(image.getId()))) {
                deleteImage(previousPrimaryImageId);
            }
        }
        return toResponse(product);
    }

    public List<ProductImageResponse> addImages(String ownerUserId, Long productId, List<MultipartFile> images) {
        Product product = findOwnedProduct(ownerUserId, productId);
        List<ProductImage> currentImages = imagesForProduct(product);
        if (images == null || images.isEmpty() || currentImages.size() + images.size() > MAX_IMAGES_PER_PRODUCT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide images; a product can have at most 10 images.");
        }

        List<ProductImage> addedImages = saveImages(ownerUserId, images);
        try {
            associateImages(addedImages, product.getId(), currentImages.size());
        } catch (RuntimeException ex) {
            deleteImages(addedImages);
            throw ex;
        }
        List<ProductImage> allImages = new ArrayList<>(currentImages);
        allImages.addAll(addedImages);
        return toImageResponses(product.getId(), allImages);
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<ProductResponse> getProducts(String ownerUserId) {
        return productRepository.findAllByOwnerUserIdOrderByUpdatedAtDesc(ownerUserId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<ProductResponse> getCatalogProducts() {
        return productRepository.findAllByOrderByUpdatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductCatalogResponse searchCatalog(
            String userId,
            String search,
            String category,
            String productType,
            String city,
            String state,
            String pincode,
            BigDecimal minimumPrice,
            BigDecimal maximumPrice,
            boolean inStock,
            boolean nearMe,
            int page,
            int size,
            String sortBy,
            String sortDirection) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Page must be non-negative and size must be between 1 and 100.");
        }
        if (minimumPrice != null && minimumPrice.signum() < 0
                || maximumPrice != null && maximumPrice.signum() < 0
                || minimumPrice != null && maximumPrice != null && minimumPrice.compareTo(maximumPrice) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Price filters must be non-negative and minimumPrice cannot exceed maximumPrice.");
        }

        if (nearMe) {
            AppUser buyer = appUserRepository.findById(userId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "A saved address is required to use the nearMe filter."));
            Address address = buyer.getAddress();
            if (address == null || address.getCity() == null || address.getCity().isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "A saved city is required to use the nearMe filter.");
            }
            city = address.getCity();
            if (state == null || state.isBlank()) {
                state = address.getState();
            }
        }

        Sort.Direction direction;
        if (sortDirection == null || sortDirection.isBlank() || "desc".equalsIgnoreCase(sortDirection)) {
            direction = Sort.Direction.DESC;
        } else if ("asc".equalsIgnoreCase(sortDirection)) {
            direction = Sort.Direction.ASC;
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sortDirection must be asc or desc.");
        }
        String normalizedSort = normalizeSortField(sortBy);
        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, normalizedSort));
        Page<Product> result = productRepository.searchCatalog(
                normalizeFilter(search),
                normalizeFilter(category),
                normalizeFilter(productType),
                normalizeFilter(city),
                normalizeFilter(state),
                normalizeFilter(pincode),
                minimumPrice,
                maximumPrice,
                inStock,
                pageable);

        return new ProductCatalogResponse(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.hasNext());
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductCatalogFiltersResponse getCatalogFilters() {
        return new ProductCatalogFiltersResponse(
                productRepository.findCatalogCategories(),
                productRepository.findCatalogProductTypes(),
                productRepository.findCatalogCities(),
                productRepository.findCatalogStates());
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductResponse getProduct(Long productId) {
        return toResponse(findProduct(productId));
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<ProductImageResponse> getProductImages(Long productId) {
        Product product = findProduct(productId);
        return toImageResponses(product.getId(), imagesForProduct(product));
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductImage getProductImage(Long productId) {
        Product product = findProduct(productId);
        List<ProductImage> images = imagesForProduct(product);
        ProductImage image = images.stream()
                .filter(candidate -> product.getImageId() != null && product.getImageId().equals(candidate.getId()))
                .findFirst()
                .orElse(images.isEmpty() ? null : images.get(0));
        if (image == null || image.getData() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product image not found.");
        }
        return image;
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ProductImage getProductImage(Long productId, String imageId) {
        ProductImage image = imagesForProduct(findProduct(productId)).stream()
                .filter(candidate -> imageId.equals(candidate.getId()))
                .findFirst()
                .orElse(null);
        if (image == null || image.getData() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product image not found.");
        }
        return image;
    }

    private Product findOwnedProduct(String ownerUserId, Long productId) {
        return productRepository.findByIdAndOwnerUserId(productId, ownerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private Product findProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private List<ProductImage> saveImages(String ownerUserId, List<MultipartFile> files) {
        if (files == null || files.isEmpty() || files.size() > MAX_IMAGES_PER_PRODUCT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Provide between 1 and 10 product images.");
        }

        List<ProductImage> savedImages = new ArrayList<>();
        try {
            for (MultipartFile file : files) {
                savedImages.add(saveImage(ownerUserId, file));
            }
            return savedImages;
        } catch (RuntimeException ex) {
            deleteImages(savedImages);
            throw ex;
        }
    }

    private void associateImages(List<ProductImage> images, Long productId, int firstDisplayOrder) {
        for (int i = 0; i < images.size(); i++) {
            ProductImage image = images.get(i);
            image.setProductId(productId.toString());
            image.setDisplayOrder(firstDisplayOrder + i);
            mongoTemplate.save(image);
        }
    }

    private List<ProductImage> imagesForProduct(Product product) {
        Query query = Query.query(Criteria.where("productId").is(product.getId().toString()))
                .with(Sort.by(Sort.Direction.ASC, "displayOrder"));
        List<ProductImage> foundImages = mongoTemplate.find(query, ProductImage.class);
        List<ProductImage> images = foundImages == null ? new ArrayList<>() : new ArrayList<>(foundImages);
        if (product.getImageId() != null
                && images.stream().noneMatch(image -> product.getImageId().equals(image.getId()))) {
            ProductImage primaryImage = mongoTemplate.findById(product.getImageId(), ProductImage.class);
            if (primaryImage != null) {
                images.add(0, primaryImage);
            }
        }
        return images;
    }

    private List<ProductImageResponse> toImageResponses(Long productId, List<ProductImage> images) {
        return images.stream()
                .map(image -> new ProductImageResponse(
                        image.getId(),
                        imageUrl(productId, image.getId()),
                        image.getOriginalFilename(),
                        image.getContentType()))
                .toList();
    }

    private String imageUrl(Long productId, String imageId) {
        return "/api/v1/products/" + productId + "/images/" + imageId;
    }

    private void deleteImages(List<ProductImage> images) {
        images.stream().map(ProductImage::getId).forEach(this::deleteImage);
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
                || request.productType() != null && request.productType().trim().length() > 100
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
        product.setProductType(request.productType() == null || request.productType().isBlank()
                ? request.category().trim()
                : request.productType().trim());
        product.setPrice(request.price());
        product.setQuantity(request.quantity());
        product.setUnit(request.unit().trim());
    }

    private ProductResponse toResponse(Product product) {
        List<ProductImage> images = imagesForProduct(product);
        List<String> imageUrls = images.stream()
                .map(image -> imageUrl(product.getId(), image.getId()))
                .toList();
        if (imageUrls.isEmpty() && product.getImageId() != null) {
            imageUrls = List.of(imageUrl(product.getId(), product.getImageId()));
        }
        return new ProductResponse(
                product.getId(),
                product.getOwnerUserId(),
                product.getName(),
                product.getDescription(),
                product.getCategory(),
                product.getProductType() == null ? product.getCategory() : product.getProductType(),
                product.getPrice(),
                product.getQuantity(),
                product.getUnit(),
                "/api/v1/products/" + product.getId() + "/image",
                imageUrls,
                sellerAddress(product, "city"),
                sellerAddress(product, "state"),
                sellerAddress(product, "pincode"),
                product.getCreatedAt(),
                product.getUpdatedAt());
    }

    private String normalizeFilter(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String normalizeSortField(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "updatedAt";
        }
        return switch (sortBy.trim().toLowerCase(Locale.ROOT)) {
            case "name" -> "name";
            case "price" -> "price";
            case "category" -> "category";
            case "type", "producttype" -> "productType";
            case "createdat" -> "createdAt";
            case "updatedat" -> "updatedAt";
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "sortBy must be one of name, price, category, type, createdAt, or updatedAt.");
        };
    }

    private String sellerAddress(Product product, String field) {
        if (product.getOwner() == null || product.getOwner().getAddress() == null) {
            return null;
        }
        Address address = product.getOwner().getAddress();
        return switch (field) {
            case "city" -> address.getCity();
            case "state" -> address.getState();
            case "pincode" -> address.getPincode();
            default -> null;
        };
    }
}