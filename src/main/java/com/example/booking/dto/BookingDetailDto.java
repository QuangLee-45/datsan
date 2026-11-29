package com.example.booking.dto;

import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record BookingDetailDto(
        Long id,
        String bookingCode,
        Long courtId,
        String courtName,
        String courtLocation,
        String googleMapsUrl,
        Long userId,
        String userName,
        String userEmail,
        String phone,
        String note,
        LocalDate bookingDate,
        Integer startHour,
        Integer totalPrice,
        String status,
        LocalDateTime createdAt
) {
    public static BookingDetailDto from(Booking b, Court c) {
        return new BookingDetailDto(
                b.getId(),
                b.getBookingCode(),
                b.getCourtId(),
                c != null ? c.getName() : "Sân #" + b.getCourtId(),
                c != null ? c.getLocation() : null,
                c != null ? c.getGoogleMapsUrl() : null,
                b.getUserId(),
                b.getUserName(),
                b.getUserEmail(),
                b.getPhone(),
                b.getNote(),
                b.getBookingDate(),
                b.getStartHour(),
                b.getTotalPrice() != null ? b.getTotalPrice() : (c != null ? c.getPricePerHour() : null),
                b.getStatus(),
                b.getCreatedAt()
        );
    }
}
