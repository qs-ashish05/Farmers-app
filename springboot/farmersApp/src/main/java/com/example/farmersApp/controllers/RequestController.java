package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.RequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class RequestController {

    @Autowired
    private RequestService requestService;

    @PostMapping("/request")
    public ResponseEntity<Registration> addRequest(@RequestBody RegistartionRequest registartionRequest) {
        Registration regReq = registartionRequest.to();
        Registration savedRegistration = requestService.saveRegistration(regReq);
        return new ResponseEntity<>(savedRegistration, HttpStatus.CREATED);
    }

    @GetMapping("/request/{id}")
    public ResponseEntity<Registration> getRequestById(@PathVariable Long id) {
        Registration registration = requestService.getRegistrationById(id);
        return new ResponseEntity<>(registration, HttpStatus.OK);
    }

    @GetMapping("/request")
    public ResponseEntity<List<Registration>> getAllRequests() {
        List<Registration> registrations = requestService.getAllRegistrations();
        return new ResponseEntity<>(registrations, HttpStatus.OK);
    }

    @DeleteMapping("/request/{id}")
    public ResponseEntity<Void> deleteRequest(@PathVariable Long id) {
        requestService.deleteRegistration(id);
        return new ResponseEntity<>(HttpStatus.NO_CONTENT);
    }
}
