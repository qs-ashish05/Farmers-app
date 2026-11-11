package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.Address;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AddressRepository extends JpaRepository<Address, String> {
}
