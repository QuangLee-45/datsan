package com.example.booking.dto;

import com.example.booking.entity.Venue;

public record VenueSummaryDto(
        Venue venue,
        int courtCount,
        int minPrice,
        int maxPrice,
        int freeSlots,
        int totalSlots
) {}
