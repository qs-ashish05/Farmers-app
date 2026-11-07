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

    @Column(unique = true)
    private String emailId;

    //Bank details
    private String accountNumber;
    private String ifscCode;
//    private String bankDocument;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private VerificationStatus verificationStatus = VerificationStatus.PENDING;

}
