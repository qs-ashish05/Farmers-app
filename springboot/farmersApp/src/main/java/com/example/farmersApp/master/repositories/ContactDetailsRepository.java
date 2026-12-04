package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.ContactDetails;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContactDetailsRepository extends JpaRepository<ContactDetails, String> {

    boolean existsByEmailIdIgnoreCase(String emailId);
}
