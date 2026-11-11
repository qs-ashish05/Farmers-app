package com.example.farmersApp.master.models;

import com.example.farmersApp.enums.MasterRegStatus;
import com.example.farmersApp.enums.Roles;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "registration")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MasterRegistration {

    @Id
    @Column(name = "request_id", nullable = false)
    private String requestId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Roles role;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MasterRegStatus status;

    @Column(name = "user_id")
    private String userId;

    @Column(name = "document_number")
    private String documentNumber;

    @Column(name = "address_number")
    private String addressNumber;
}
