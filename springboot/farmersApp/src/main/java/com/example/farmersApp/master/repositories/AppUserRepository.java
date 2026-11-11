package com.example.farmersApp.master.repositories;

import com.example.farmersApp.master.models.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, String> {

    boolean existsByPanNumberIgnoreCase(String panNumber);
}
