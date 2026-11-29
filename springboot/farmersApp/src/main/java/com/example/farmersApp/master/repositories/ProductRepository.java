package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findAllByOwnerUserIdOrderByUpdatedAtDesc(String ownerUserId);

    Optional<Product> findByIdAndOwnerUserId(Long id, String ownerUserId);
}