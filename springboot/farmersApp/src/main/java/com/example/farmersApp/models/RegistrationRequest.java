package com.example.farmersApp.models;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.*;

@Entity
@Table
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistrationRequest {

    private Long requesId;

    private String firstName;
    private String LastName;

    private String panNumber;
//    private String panDocument;


    // address data
    private String adrcLine1;
    private String adrcLine2;
    private String State;  // this should be drop down
    private String City;  // drop down
    private String Pincode; //dropdown


    // Contact info
    private String phoneNumber;
    private String emailId;

    //Bank details
    private String accountNumber;
    private String ifscCode;
//    private String bankDocument;



}
