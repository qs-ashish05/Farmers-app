package com.example.farmersApp.master.models;

import com.example.farmersApp.enums.Roles;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "app_user")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AppUser {

    @Id
    @Column(name = "user_id", nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "role", nullable = false)
    private Roles role;

    @Column(name = "pan_number")
    private String panNumber;

    @Column(name = "full_name")
    private String fullName;

    @Column(name = "hashed_password", nullable = false)
    private String password;

    @Column(name = "document_number")
    private String documentNumber;

    @Column(name = "address_number")
    private String addressNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "address_number", referencedColumnName = "address_number", insertable = false, updatable = false)
    private Address address;

    @Column(name = "bank_number")
    private String bankNumber;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean isActive = true;
}
