package com.example.farmersApp.services;

import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.AppUser;
import com.example.farmersApp.master.models.Product;
import com.example.farmersApp.master.repositories.AppUserRepository;
import com.example.farmersApp.master.repositories.CartItemRepository;
import com.example.farmersApp.master.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ShoppingCartServiceTest {

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private AppUserRepository appUserRepository;

    @InjectMocks
    private ShoppingCartService shoppingCartService;

    @Test
    void preventsBuyerFromAddingTheirOwnProduct() {
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(activeUser("buyer-1", Roles.USER)));
        when(productRepository.findById(12L)).thenReturn(Optional.of(product(12L, "buyer-1", "10")));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> shoppingCartService.setItemQuantity("buyer-1", 12L, new BigDecimal("1")));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void rejectsQuantityAboveCurrentStock() {
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(activeUser("buyer-1", Roles.USER)));
        when(productRepository.findById(12L)).thenReturn(Optional.of(product(12L, "farmer-2", "1")));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> shoppingCartService.setItemQuantity("buyer-1", 12L, new BigDecimal("2")));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(cartItemRepository, never()).save(any());
    }

    @Test
    void setsQuantityAndReturnsCartTotal() {
        AppUser buyer = activeUser("buyer-1", Roles.USER);
        Product product = product(12L, "farmer-2", "10");
        AtomicReference<com.example.farmersApp.master.models.CartItem> savedItem = new AtomicReference<>();
        when(appUserRepository.findById("buyer-1")).thenReturn(Optional.of(buyer));
        when(productRepository.findById(12L)).thenReturn(Optional.of(product));
        when(cartItemRepository.findByBuyerUserIdAndProductIdForUpdate("buyer-1", 12L))
                .thenReturn(Optional.empty());
        when(cartItemRepository.save(any())).thenAnswer(invocation -> {
            savedItem.set(invocation.getArgument(0));
            return savedItem.get();
        });
        when(cartItemRepository.findAllByBuyerUserIdOrderByCreatedAtAsc("buyer-1"))
                .thenAnswer(invocation -> List.of(savedItem.get()));

        var cart = shoppingCartService.setItemQuantity("buyer-1", 12L, new BigDecimal("2.000"));

        assertEquals(1, cart.items().size());
        assertEquals(new BigDecimal("2.000"), cart.items().get(0).quantity());
        assertEquals(new BigDecimal("40.00"), cart.totalAmount());
    }

    private AppUser activeUser(String userId, Roles role) {
        return AppUser.builder().userId(userId).role(role).isActive(true).build();
    }

    private Product product(Long id, String ownerUserId, String quantity) {
        return Product.builder()
                .id(id)
                .ownerUserId(ownerUserId)
                .name("Tomato")
                .price(new BigDecimal("20.00"))
                .quantity(new BigDecimal(quantity))
                .unit("kg")
                .build();
    }
}