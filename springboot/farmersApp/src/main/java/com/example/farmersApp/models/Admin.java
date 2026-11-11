package com.example.farmersApp.models;

/**
 * Marker/DTO-style admin identity.
 * Actual login credentials live in masterDb.user_credentials.
 */
public class Admin {

    private String username;
    private String password;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }
}
