package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.VerificationStatus;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RequestDecisionResponse {
    private boolean success;
    private String message;
    private Long requestId;
    private VerificationStatus status;
    private String userId;
    private String temporaryPassword;
}
