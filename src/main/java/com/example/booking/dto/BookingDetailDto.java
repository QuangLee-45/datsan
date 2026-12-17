package com.example.booking.dto;

import com.example.booking.entity.Booking;
import com.example.booking.entity.BookingPayment;
import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record BookingDetailDto(
        Long id,
        String bookingCode,
        Long venueId,
        String venueName,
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
        LocalDateTime createdAt,
        String paymentMethod,
        String paymentStatus,
        String transferCode,
        String proofReference,
        LocalDateTime paidAt,
        String verifiedBy
) {
    public static BookingDetailDto from(Booking b, Court c, Venue v) {
        return from(b, c, v, null);
    }

    public static BookingDetailDto from(Booking b, Court c, Venue v, BookingPayment p) {
        String loc = v != null && v.getAddress() != null ? v.getAddress() : (c != null ? c.getLocation() : null);
        String maps = v != null && v.getGoogleMapsUrl() != null ? v.getGoogleMapsUrl() : (c != null ? c.getGoogleMapsUrl() : null);
        String payMethod = p != null ? p.getPaymentMethod() : "VIETQR";
        String payStatus = p != null
                ? p.getPaymentStatus()
                : ("CONFIRMED".equals(b.getStatus()) ? "VERIFIED" : "UNPAID");
        String tCode = (p != null && p.getTransferCode() != null && !p.getTransferCode().isBlank())
                ? p.getTransferCode()
                : b.getBookingCode();
        String proof = p != null ? p.getProofReference() : null;
        LocalDateTime paidAt = p != null ? p.getPaidAt() : null;
        String verifiedBy = p != null ? p.getVerifiedBy() : null;

        return new BookingDetailDto(
                b.getId(),
                b.getBookingCode(),
                v != null ? v.getId() : (c != null ? c.getVenueId() : null),
                v != null ? v.getName() : null,
                b.getCourtId(),
                c != null ? c.getName() : "Sân #" + b.getCourtId(),
                loc,
                maps,
                b.getUserId(),
                b.getUserName(),
                b.getUserEmail(),
                b.getPhone(),
                b.getNote(),
                b.getBookingDate(),
                b.getStartHour(),
                b.getTotalPrice() != null ? b.getTotalPrice() : (c != null ? c.getPricePerHour() : null),
                b.getStatus(),
                b.getCreatedAt(),
                payMethod,
                payStatus,
                tCode,
                proof,
                paidAt,
                verifiedBy
        );
    }
}
