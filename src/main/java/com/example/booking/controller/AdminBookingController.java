package com.example.booking.controller;

import com.example.booking.dto.BookingDetailDto;
import com.example.booking.entity.Booking;
import com.example.booking.entity.BookingPayment;
import com.example.booking.entity.Court;
import com.example.booking.entity.CourtPass;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingPaymentRepository;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtPassRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingEventBroker;
import com.example.booking.service.BookingTimePolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
@Tag(name = "Admin Bookings")
public class AdminBookingController {

    private final BookingRepository bookingRepo;
    private final BookingPaymentRepository paymentRepo;
    private final CourtRepository courtRepo;
    private final VenueRepository venueRepo;
    private final CourtPassRepository passRepo;
    private final BookingEventBroker eventBroker;

    @GetMapping
    public Map<String, Object> listAll(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status) {
        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));

        List<Booking> raw = bookingRepo.findAllByOrderByCreatedAtDesc();
        if (date != null) {
            raw = raw.stream().filter(b -> date.equals(b.getBookingDate())).toList();
        }
        List<Long> ids = raw.stream().map(Booking::getId).toList();
        Map<Long, BookingPayment> paymentMap = ids.isEmpty()
                ? Map.of()
                : paymentRepo.findByBookingIdIn(ids).stream()
                        .collect(Collectors.toMap(BookingPayment::getBookingId, Function.identity(), (a, b) -> b));

        List<BookingDetailDto> allForDate = raw.stream()
                .map(b -> {
                    Court c = courtMap.get(b.getCourtId());
                    Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;
                    return BookingDetailDto.from(b, c, v, paymentMap.get(b.getId()));
                })
                .toList();

        long pendingCount = allForDate.stream().filter(b -> "PENDING".equals(b.status())).count();
        long paidWaitingCount = allForDate.stream()
                .filter(b -> "PENDING".equals(b.status())
                        && ("PAID_WAITING_ADMIN".equals(b.paymentStatus()) || "PAY_AT_VENUE_PENDING".equals(b.paymentStatus())))
                .count();
        long confirmedCount = allForDate.stream().filter(b -> "CONFIRMED".equals(b.status())).count();
        long cancelledCount = allForDate.stream().filter(b -> "CANCELLED".equals(b.status())).count();
        long totalRevenue = allForDate.stream()
                .filter(b -> "CONFIRMED".equals(b.status()))
                .mapToLong(b -> b.totalPrice() != null ? b.totalPrice() : 0L)
                .sum();

        List<BookingDetailDto> filtered;
        if (status != null && !status.isBlank()) {
            if ("ACTIVE".equalsIgnoreCase(status)) {
                filtered = allForDate.stream()
                        .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.status()))
                        .toList();
            } else if ("PAID_WAITING".equalsIgnoreCase(status)) {
                filtered = allForDate.stream()
                        .filter(b -> "PENDING".equals(b.status())
                                && ("PAID_WAITING_ADMIN".equals(b.paymentStatus()) || "PAY_AT_VENUE_PENDING".equals(b.paymentStatus())))
                        .toList();
            } else {
                filtered = allForDate.stream()
                        .filter(b -> status.equalsIgnoreCase(b.status()))
                        .toList();
            }
        } else {
            filtered = allForDate;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("bookings", filtered);
        result.put("pendingCount", pendingCount);
        result.put("paidWaitingCount", paidWaitingCount);
        result.put("confirmedCount", confirmedCount);
        result.put("cancelledCount", cancelledCount);
        result.put("totalRevenue", totalRevenue);
        return result;
    }

    @PatchMapping("/{id}/confirm")
    @Transactional
    public BookingDetailDto confirm(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        Booking b = bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));
        if ("CANCELLED".equals(b.getStatus())) {
            throw new IllegalStateException("Không thể xác nhận đơn đã bị huỷ");
        }
        b.setStatus("CONFIRMED");
        Booking saved = bookingRepo.save(b);
        LocalDateTime now = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        BookingPayment payment = paymentRepo.findByBookingId(saved.getId())
                .orElseGet(() -> BookingPayment.builder()
                        .bookingId(saved.getId())
                        .userId(saved.getUserId())
                        .amount(saved.getTotalPrice() != null ? saved.getTotalPrice() : 80000)
                        .transferCode(saved.getBookingCode())
                        .paymentMethod("VIETQR")
                        .build());
        payment.setPaymentStatus("VERIFIED");
        if (payment.getPaidAt() == null) {
            payment.setPaidAt(now);
        }
        payment.setVerifiedAt(now);
        payment.setVerifiedBy(principal != null ? principal.getDisplayName() : "Admin");
        paymentRepo.save(payment);

        eventBroker.publish("BOOKING_CONFIRMED", "Admin đã xác nhận thanh toán & chấp nhận sân!");
        return toDetail(saved);
    }

    @PatchMapping("/{id}/cancel")
    @Transactional
    public BookingDetailDto cancel(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        Booking b = bookingRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Booking not found"));
        if ("CANCELLED".equals(b.getStatus())) {
            throw new IllegalStateException("Đơn đặt sân này đã bị huỷ trước đó");
        }
        b.setStatus("CANCELLED");
        Booking saved = bookingRepo.save(b);
        LocalDateTime now = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        paymentRepo.findByBookingId(saved.getId()).ifPresent(payment -> {
            if ("VERIFIED".equals(payment.getPaymentStatus()) || "PAID_WAITING_ADMIN".equals(payment.getPaymentStatus())) {
                payment.setPaymentStatus("REFUNDED");
            } else {
                payment.setPaymentStatus("REJECTED");
            }
            payment.setVerifiedAt(now);
            payment.setVerifiedBy(principal != null ? principal.getDisplayName() : "Admin");
            paymentRepo.save(payment);
        });
        List<CourtPass> openPasses = passRepo.findByBookingIdAndStatus(b.getId(), "OPEN");
        if (!openPasses.isEmpty()) {
            openPasses.forEach(p -> p.setStatus("CANCELLED"));
            passRepo.saveAll(openPasses);
        }
        eventBroker.publish("BOOKING_CANCELLED", "Admin vừa huỷ một đơn đặt sân");
        return toDetail(saved);
    }

    private BookingDetailDto toDetail(Booking b) {
        Court c = courtRepo.findById(b.getCourtId()).orElse(null);
        Venue v = (c != null && c.getVenueId() != null) ? venueRepo.findById(c.getVenueId()).orElse(null) : null;
        BookingPayment payment = paymentRepo.findByBookingId(b.getId()).orElse(null);
        return BookingDetailDto.from(b, c, v, payment);
    }
}
