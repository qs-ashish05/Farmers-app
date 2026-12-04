package com.example.farmersApp.master.repositories;

import com.example.farmersApp.enums.PaymentAttemptStatus;
import com.example.farmersApp.master.models.PaymentAttempt;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentAttemptRepository extends JpaRepository<PaymentAttempt, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from PaymentAttempt attempt where attempt.id = :id and attempt.buyerUserId = :buyerUserId")
    Optional<PaymentAttempt> findByIdAndBuyerUserIdForUpdate(
            @Param("id") Long id,
            @Param("buyerUserId") String buyerUserId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select attempt from PaymentAttempt attempt where attempt.id = :id")
    Optional<PaymentAttempt> findByIdForUpdate(@Param("id") Long id);

    List<PaymentAttempt> findAllByStatusInAndExpiresAtBefore(
            Collection<PaymentAttemptStatus> statuses,
            LocalDateTime expiresAt);
}