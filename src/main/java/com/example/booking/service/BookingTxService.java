package com.example.booking.service;

import com.example.booking.dto.BookingRequest;
import com.example.booking.entity.Booking;
import com.example.booking.exception.SlotAlreadyBookedException;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class BookingTxService {

    private final BookingRepository bookingRepo;
    private final CourtRepository courtRepo;

    @Transactional
    public Booking createBooking(BookingRequest r) {
        courtRepo.findById(r.courtId())
                .orElseThrow(() -> new NoSuchElementException("Court not found"));

        boolean taken = bookingRepo.existsByCourtIdAndBookingDateAndStartHourAndStatus(
                r.courtId(), r.bookingDate(), r.startHour(), "CONFIRMED");
        if (taken) {
            throw new SlotAlreadyBookedException("Khung giờ đã có người đặt");
        }

        return bookingRepo.save(Booking.builder()
                .courtId(r.courtId())
                .userName(r.userName().trim())
                .bookingDate(r.bookingDate())
                .startHour(r.startHour())
                .status("CONFIRMED")
                .build());
    }
}
