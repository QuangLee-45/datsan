package com.example.booking.dto;

public record NearbyMapVenueDto(
        Long venueId,
        String name,
        String address,
        String openHours,
        Double latitude,
        Double longitude,
        String googleMapsUrl,
        Double distanceKm,
        String source,
        int courtCount,
        int minPrice,
        int maxPrice,
        int freeSlots,
        int totalSlots
) {}
