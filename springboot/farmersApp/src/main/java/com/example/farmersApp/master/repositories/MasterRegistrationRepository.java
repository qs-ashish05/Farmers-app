package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.MasterRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MasterRegistrationRepository extends JpaRepository<MasterRegistration, String> {
}
