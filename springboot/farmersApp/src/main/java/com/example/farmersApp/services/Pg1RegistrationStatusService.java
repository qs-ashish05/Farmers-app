package com.example.farmersApp.services;

import com.example.farmersApp.enums.VerificationStatus;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Pg1RegistrationStatusService {

    @Autowired
    private RequestRepository requestRepository;

    @Transactional(transactionManager = "pg1TransactionManager")
    public Registration updateStatus(Long requestId, VerificationStatus status, String remarks) {
        Registration registration = requestRepository.findById(requestId)
                .orElseThrow(() -> new RuntimeException("Registration not found with id: " + requestId));
        registration.setVerificationStatus(status);
        registration.setRemarks(remarks);
        return requestRepository.save(registration);
    }
}
