package com.example.farmersApp.models;

import com.example.farmersApp.enums.VerificationStatus;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "registration")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Registration {

    @Id
    @Column(nullable = false)
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long requesId;

    private String role;  // from the drop down enum

    private String firstName;
    private String LastName;
    private String fullName;

    private String panNumber;
    private String panDocumentId; // MongoDB document ID for PAN PDF


    // address data
    private String adrcLine1;
    private String adrcLine2;
    private String state;
    private String district;
    private String city;
    private String pincode;


    // Contact info
    private String phoneNumber;

    @Column(unique = true)
    private String emailId;

    //Bank details
    private String accountNumber;
    private String ifscCode;
    private String bankDocumentId; // MongoDB document ID for bank PDF

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

    @Column(length = 1000)
    private String remarks;

}
