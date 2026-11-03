package com.example.farmersApp.services;

import com.example.farmersApp.models.Registration;
import com.example.farmersApp.repositories.RequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class RequestService {

    @Autowired
    private RequestRepository requestRepository;

    public Registration saveRegistration(Registration registration) {
        return requestRepository.save(registration);
    }

    public Registration getRegistrationById(Long id) {
        return requestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Registration not found with id: " + id));
    }

    public java.util.List<Registration> getAllRegistrations() {
        return requestRepository.findAll();
    }

    public void deleteRegistration(Long id) {
        requestRepository.deleteById(id);
    }
}
