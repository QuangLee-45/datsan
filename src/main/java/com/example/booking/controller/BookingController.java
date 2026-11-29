package com.example.booking.controller;

import com.example.booking.dto.BookingRequest;
import com.example.booking.entity.Booking;
import com.example.booking.repository.BookingRepository;
import com.example.booking.service.BookingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
@Tag(name = "Bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BookingRepository bookingRepo;

    @PostMapping
    public ResponseEntity<Booking> book(@Valid @RequestBody BookingRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.book(req));
    }

    @GetMapping("/{id}")
    public Booking get(@PathVariable Long id) {
        return bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));
    }

    @GetMapping
    public List<Booking> listByCourtAndDate(
            @RequestParam Long courtId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookingRepo.findByCourtIdAndBookingDateOrderByStartHourAsc(courtId, date);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(@PathVariable Long id) {
        Booking b = bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));
        b.setStatus("CANCELLED");
        bookingRepo.save(b);
        return ResponseEntity.noContent().build();
    }
}
