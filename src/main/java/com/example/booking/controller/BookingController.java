package com.example.booking.controller;

import com.example.booking.dto.BookingDetailDto;
import com.example.booking.dto.BookingRequest;
import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingService;
import com.example.booking.service.BookingTimePolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
@Tag(name = "Bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BookingRepository bookingRepo;
    private final CourtRepository courtRepo;
    private final VenueRepository venueRepo;
    private final BookingTimePolicy timePolicy;

    @PostMapping
    public ResponseEntity<Booking> book(
            @Valid @RequestBody BookingRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.book(req, principal));
    }

    @GetMapping("/my")
    public List<BookingDetailDto> myBookings(@AuthenticationPrincipal AppUserPrincipal principal) {
        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));
        return bookingRepo.findByUserIdOrderByBookingDateDescStartHourDesc(principal.getUserId())
                .stream()
                .map(b -> {
                    Court c = courtMap.get(b.getCourtId());
                    Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;
                    return BookingDetailDto.from(b, c, v);
                })
                .toList();
    }

    @GetMapping("/{id}")
    public BookingDetailDto get(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        Booking b = bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));
        boolean isOwner = principal != null && b.getUserId() != null && b.getUserId().equals(principal.getUserId());
        boolean isAdmin = principal != null && principal.isAdmin();
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("Bạn không có quyền xem đơn đặt sân này");
        }
        Court c = courtRepo.findById(b.getCourtId()).orElse(null);
        Venue v = (c != null && c.getVenueId() != null) ? venueRepo.findById(c.getVenueId()).orElse(null) : null;
        return BookingDetailDto.from(b, c, v);
    }

    @GetMapping
    public List<Booking> listByCourtAndDate(
            @RequestParam Long courtId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return bookingRepo.findByCourtIdAndBookingDateOrderByStartHourAsc(courtId, date);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        Booking b = bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));

        boolean isOwner = principal != null && b.getUserId() != null && b.getUserId().equals(principal.getUserId());
        boolean isAdmin = principal != null && principal.isAdmin();
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("Bạn chỉ có thể huỷ lịch đặt của chính mình");
        }

        timePolicy.validateCanCancel(b, isAdmin);

        b.setStatus("CANCELLED");
        bookingRepo.save(b);
        return ResponseEntity.noContent().build();
    }
}
