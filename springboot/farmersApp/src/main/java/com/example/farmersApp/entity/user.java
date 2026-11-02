package com.example.farmersApp.entity;

import jakarta.persistence.Table;

@Table(name = "users")
public class user {

    private long userid;
    private String username;

}
