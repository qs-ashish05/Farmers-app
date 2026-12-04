package com.example.farmersApp.services;

import com.example.farmersApp.dtos.CartLineResponse;
import com.example.farmersApp.dtos.ShoppingCartResponse;
import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.CartItem;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.CartItemRepository;
import com.example.farmersApp.master.repositories.ProductRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Service
public class ShoppingCartService {

    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final AppUserRepository appUserRepository;

    public ShoppingCartService(
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            AppUserRepository appUserRepository) {
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.appUserRepository = appUserRepository;
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public ShoppingCartResponse getCart(String buyerUserId) {
        requireBuyer(buyerUserId);
        List<CartLineResponse> items = cartItemRepository.findAllByBuyerUserIdOrderByCreatedAtAsc(buyerUserId)
                .stream()
                .map(item -> toCartLine(item, findProduct(item.getProductId())))
                .toList();
        return new ShoppingCartResponse(items, items.stream()
                .map(CartLineResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public ShoppingCartResponse setItemQuantity(String buyerUserId, Long productId, BigDecimal quantity) {
        requireBuyer(buyerUserId);
        if (quantity == null || quantity.signum() <= 0 || quantity.stripTrailingZeros().scale() > 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cart quantity must be positive and may have at most three decimal places.");
        }
        Product product = findProduct(productId);
        if (buyerUserId.equals(product.getOwnerUserId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You cannot add your own product to the cart.");
        }
        if (product.getQuantity().compareTo(quantity) < 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Requested quantity is greater than available stock.");
        }

        CartItem item = cartItemRepository.findByBuyerUserIdAndProductIdForUpdate(buyerUserId, productId)
                .orElseGet(() -> CartItem.builder()
                        .buyerUserId(buyerUserId)
                        .productId(productId)
                        .build());
        item.setQuantity(quantity);
        try {
            cartItemRepository.save(item);
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This product was added to the cart concurrently. Refresh the cart and retry.", ex);
        }
        return getCart(buyerUserId);
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public ShoppingCartResponse removeItem(String buyerUserId, Long productId) {
        requireBuyer(buyerUserId);
        cartItemRepository.deleteByBuyerUserIdAndProductId(buyerUserId, productId);
        return getCart(buyerUserId);
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public ShoppingCartResponse clearCart(String buyerUserId) {
        requireBuyer(buyerUserId);
        cartItemRepository.deleteAllByBuyerUserId(buyerUserId);
        return new ShoppingCartResponse(List.of(), BigDecimal.ZERO.setScale(2));
    }

    private AppUser requireBuyer(String buyerUserId) {
        AppUser buyer = appUserRepository.findById(buyerUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "An approved User account is required."));
        if (buyer.getRole() != Roles.USER || !buyer.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only active User accounts can use a shopping cart.");
        }
        return buyer;
    }

    private Product findProduct(Long productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found."));
    }

    private CartLineResponse toCartLine(CartItem item, Product product) {
        BigDecimal lineTotal = product.getPrice().multiply(item.getQuantity()).setScale(2, RoundingMode.HALF_UP);
        return new CartLineResponse(
                product.getId(),
                product.getName(),
                "/api/v1/products/" + product.getId() + "/image",
                product.getPrice(),
                item.getQuantity(),
                product.getUnit(),
                lineTotal);
    }
}