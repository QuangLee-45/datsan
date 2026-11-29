package com.example.booking.dto;

import jakarta.validation.constraints.NotBlank;

public record PartnerSyncRequest(
        @NotBlank String name,
        String address,
        Double latitude,
        Double longitude,
        String googleMapsUrl
) {}
