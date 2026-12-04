package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.CustomerOrder;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerOrderRepository extends JpaRepository<CustomerOrder, Long> {

    List<CustomerOrder> findAllByBuyerUserIdOrderByCreatedAtDesc(String buyerUserId);

    List<CustomerOrder> findAllBySellerUserIdOrderByCreatedAtDesc(String sellerUserId);

    List<CustomerOrder> findAllByPaymentAttemptIdOrderByIdAsc(Long paymentAttemptId);

    Optional<CustomerOrder> findByIdAndBuyerUserId(Long id, String buyerUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select customerOrder from CustomerOrder customerOrder where customerOrder.id = :id and customerOrder.buyerUserId = :buyerUserId")
    Optional<CustomerOrder> findByIdAndBuyerUserIdForUpdate(
            @Param("id") Long id,
            @Param("buyerUserId") String buyerUserId);

    Optional<CustomerOrder> findByIdAndSellerUserId(Long id, String sellerUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select customerOrder from CustomerOrder customerOrder where customerOrder.id = :id and customerOrder.sellerUserId = :sellerUserId")
    Optional<CustomerOrder> findByIdAndSellerUserIdForUpdate(
            @Param("id") Long id,
            @Param("sellerUserId") String sellerUserId);
}