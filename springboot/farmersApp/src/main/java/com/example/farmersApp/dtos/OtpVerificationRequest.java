package com.example.farmersApp.dtos;

import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class OtpVerificationRequest {

    private Long requestId;
    private String otp;
}
