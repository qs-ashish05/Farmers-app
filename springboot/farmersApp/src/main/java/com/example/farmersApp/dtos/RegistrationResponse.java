package com.example.farmersApp.dtos;

import lombok.*;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class RegistrationResponse {

    private Long requestId;
    private String message;
}
