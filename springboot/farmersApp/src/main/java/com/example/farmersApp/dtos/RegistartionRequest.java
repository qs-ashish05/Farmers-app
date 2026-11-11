package com.example.farmersApp.dtos;

import com.example.farmersApp.models.Registration;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RegistartionRequest {

    private String role;  // from the drop down enum

    private String firstName;
    private String LastName;

    private String panNumber;
    private String panDocumentId; // MongoDB document ID for PAN PDF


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
    private String bankDocumentId; // MongoDB document ID for bank PDF

    public Registration to(){
        return Registration.builder()
                .role(this.role)
                .firstName(this.firstName)
                .LastName(this.LastName)
                .panNumber(this.panNumber)
                .panDocumentId(this.panDocumentId)
                .adrcLine1(this.adrcLine1)
                .adrcLine2(this.adrcLine2)
                .State(this.State)
                .City(this.City)
                .Pincode(this.Pincode)
                .phoneNumber(this.phoneNumber)
                .emailId(this.emailId)
                .accountNumber(this.accountNumber)
                .ifscCode(this.ifscCode)
                .bankDocumentId(this.bankDocumentId)
                .build();
    }
}
