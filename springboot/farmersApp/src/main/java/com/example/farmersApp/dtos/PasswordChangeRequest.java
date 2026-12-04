package com.example.farmersApp.dtos;

public record PasswordChangeRequest(String currentPassword, String newPassword) {
}