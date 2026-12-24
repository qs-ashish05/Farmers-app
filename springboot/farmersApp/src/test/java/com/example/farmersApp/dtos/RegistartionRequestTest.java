package com.example.farmersApp.dtos;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class RegistartionRequestTest {

    @Test
    void mapsDistrictToRegistrationEntity() {
        RegistartionRequest request = new RegistartionRequest();
        request.setDistrict("Pune");

        assertEquals("Pune", request.to().getDistrict());
    }
}