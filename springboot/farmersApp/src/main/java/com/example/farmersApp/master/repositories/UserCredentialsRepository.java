package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.UserCredentials;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserCredentialsRepository extends JpaRepository<UserCredentials, String> {
}
