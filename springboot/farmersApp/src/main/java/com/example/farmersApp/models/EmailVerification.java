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
public class EmailVerification {

    private String eamilId;
    private Integer otp;
    private boolean isVerified;  // by efault we wil keep this as false
}
