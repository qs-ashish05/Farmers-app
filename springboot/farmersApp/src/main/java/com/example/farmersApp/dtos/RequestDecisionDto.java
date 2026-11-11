package com.example.farmersApp.dtos;

import com.example.farmersApp.enums.VerificationStatus;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RequestDecisionDto {

    @JsonProperty("req_id")
    private Long reqId;

    /**
     * Must be APPROVED or REJECTED (see VerificationStatus).
     */
    private VerificationStatus status;

    private String remarks;
}
