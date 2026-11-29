package com.example.booking.controller;

import com.example.booking.dto.BookingDetailDto;
import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
@Tag(name = "Admin Bookings")
public class AdminBookingController {

    private final BookingRepository bookingRepo;
    private final CourtRepository courtRepo;
    private final VenueRepository venueRepo;

    @GetMapping
    public Map<String, Object> listAll(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));

        List<Booking> raw = bookingRepo.findAllByOrderByCreatedAtDesc();
        if (date != null) {
            raw = raw.stream().filter(b -> date.equals(b.getBookingDate())).toList();
        }

        List<BookingDetailDto> dtos = raw.stream()
                .map(b -> {
                    Court c = courtMap.get(b.getCourtId());
                    Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;
                    return BookingDetailDto.from(b, c, v);
                })
                .toList();

        long confirmedCount = dtos.stream().filter(b -> "CONFIRMED".equals(b.status())).count();
        long cancelledCount = dtos.stream().filter(b -> "CANCELLED".equals(b.status())).count();
        long totalRevenue = dtos.stream()
                .filter(b -> "CONFIRMED".equals(b.status()))
                .mapToLong(b -> b.totalPrice() != null ? b.totalPrice() : 0L)
                .sum();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bookings", dtos);
        result.put("confirmedCount", confirmedCount);
        result.put("cancelledCount", cancelledCount);
        result.put("totalRevenue", totalRevenue);
        return result;
    }
}
