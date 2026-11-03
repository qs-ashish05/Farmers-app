package com.example.farmersApp.repositories;


import com.example.farmersApp.models.Registration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequestRepository extends JpaRepository<Registration, Long> {
}
