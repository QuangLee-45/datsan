package com.example.booking.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record BookingRequest(
        @NotNull Long courtId,
        @NotBlank String userName,
        @NotNull @FutureOrPresent LocalDate bookingDate,
        @NotNull @Min(0) @Max(23) Integer startHour
) {}
