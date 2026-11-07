package com.example.farmersApp.controllers;

import com.example.farmersApp.dtos.RegistartionRequest;
import com.example.farmersApp.models.EmailVerification;
import com.example.farmersApp.models.Registration;
import com.example.farmersApp.services.RequestService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Random;

@RestController
@RequestMapping("/api/v1")
public class RequestController {

    @Autowired
    private RequestService requestService;

    @PostMapping("/request")
    public ResponseEntity<Registration> addRequest(@RequestBody RegistartionRequest registartionRequest) {
        Registration regReq = registartionRequest.to();

        // extartc the email / phone number form this data
         String email = regReq.getEmailId();
         String phoneNumber = regReq.getPhoneNumber();

         Integer otp = new Random().nextInt(9000) + 1000;


        // store the email, phone number and and random Generated otp of 4 digits into the table named OTP

        // on some other end point check for otp against the same email/phone

        // if OTP verification completed then store the reques data into the database


        Registration savedRegistration = requestService.saveRegistration(regReq);
        return new ResponseEntity<>(savedRegistration, HttpStatus.CREATED);
    }


    @PostMapping("/otp/store")
    public void SaveOTPintoDb(@RequestBody RegistartionRequest registartionRequest){
        Registration regReq = registartionRequest.to();

        String email = regReq.getEmailId();
        String phoneNumber = regReq.getPhoneNumber();
        Integer otp = new Random().nextInt(9000) + 1000;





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
