package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.VerificationStatus;
import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RequestStatusResponse {

    private Long requestId;
    private String panNumber;
    private VerificationStatus status;
    private String remarks;
    private String message;
}
