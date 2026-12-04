package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.CartItem;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findAllByBuyerUserIdOrderByCreatedAtAsc(String buyerUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from CartItem item where item.buyerUserId = :buyerUserId order by item.createdAt, item.id")
    List<CartItem> findAllByBuyerUserIdForUpdate(@Param("buyerUserId") String buyerUserId);

    Optional<CartItem> findByBuyerUserIdAndProductId(String buyerUserId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from CartItem item where item.buyerUserId = :buyerUserId and item.productId = :productId")
    Optional<CartItem> findByBuyerUserIdAndProductIdForUpdate(
            @Param("buyerUserId") String buyerUserId,
            @Param("productId") Long productId);

    void deleteByBuyerUserIdAndProductId(String buyerUserId, Long productId);

    void deleteAllByBuyerUserId(String buyerUserId);
}