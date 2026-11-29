package com.example.booking.dto;

import com.example.booking.entity.Venue;

import java.util.List;

public record VenueScheduleResponse(
        Venue venue,
        List<CourtScheduleResponse> courts
) {}
