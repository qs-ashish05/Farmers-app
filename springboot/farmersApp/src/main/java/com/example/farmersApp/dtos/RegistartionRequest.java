package com.example.farmersApp.dtos;

import com.example.farmersApp.models.Registration;
import com.fasterxml.jackson.annotation.JsonAlias;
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
    private String fullName;

    private String panNumber;
    private String panDocumentId; // MongoDB document ID for PAN PDF


    // address data
    @JsonAlias("addressLine1")
    private String adrcLine1;
    @JsonAlias("addressLine2")
    private String adrcLine2;
    @JsonAlias("State")
    private String state;
    @JsonAlias("District")
    private String district;
    @JsonAlias("City")
    private String city;
    @JsonAlias("Pincode")
    private String pincode;


    // Contact info
    @JsonAlias("mobileNumber")
    private String phoneNumber;
    @JsonAlias("email")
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
                .fullName(this.fullName)
                .panNumber(this.panNumber)
                .panDocumentId(this.panDocumentId)
                .adrcLine1(this.adrcLine1)
                .adrcLine2(this.adrcLine2)
                .state(this.state)
                .district(this.district)
                .city(this.city)
                .pincode(this.pincode)
                .phoneNumber(this.phoneNumber)
                .emailId(this.emailId)
                .accountNumber(this.accountNumber)
                .ifscCode(this.ifscCode)
                .bankDocumentId(this.bankDocumentId)
                .build();
    }
}
