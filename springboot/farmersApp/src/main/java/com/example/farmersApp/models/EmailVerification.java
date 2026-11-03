package com.example.farmersApp.models;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "email_verification")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailVerification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String eamilId;

    private Integer otp;

    @Column(nullable = false)
    @Builder.Default
    private boolean isVerified = false;  // by default we will keep this as false
}
