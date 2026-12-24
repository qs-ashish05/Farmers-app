package com.example.farmersApp.repositories;


import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RequestRepository extends JpaRepository<Registration, Long> {

    List<Registration> findByPanNumberIgnoreCase(String panNumber);

    List<Registration> findByEmailIdIgnoreCase(String emailId);

    boolean existsByEmailIdIgnoreCase(String emailId);

    Optional<Registration> findFirstByPanNumberIgnoreCaseOrderByRequesIdDesc(String panNumber);

    boolean existsByPanNumberIgnoreCaseAndVerificationStatus(String panNumber, VerificationStatus status);

    boolean existsByPanNumberIgnoreCaseAndVerificationStatusIn(String panNumber, Collection<VerificationStatus> statuses);

    List<Registration> findByVerificationStatusIn(Collection<VerificationStatus> statuses);
}
