package com.example.farmersApp.dtos;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AdminLoginResponse {
    private boolean success;
    private String message;
    private String token;
    private String userId;
    private String role;
}
