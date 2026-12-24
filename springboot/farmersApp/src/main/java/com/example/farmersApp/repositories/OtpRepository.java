package com.example.farmersApp.repositories;

import com.example.farmersApp.models.Otp;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OtpRepository extends JpaRepository<Otp, Long> {

    Optional<Otp> findByRequestId(Long requestId);

    void deleteByRequestId(Long requestId);

}
