package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.BankDetails;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BankDetailsRepository extends JpaRepository<BankDetails, String> {
}
