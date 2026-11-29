package com.example.booking.dto;

import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;

import java.util.List;
import java.util.Map;

public record CourtScheduleResponse(
        Court court,
        Map<Integer, Boolean> slots,
        List<Booking> bookings
) {}
