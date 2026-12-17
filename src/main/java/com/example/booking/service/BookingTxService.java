package com.example.booking.service;

import com.example.booking.dto.BookingRequest;
import com.example.booking.entity.Booking;
import com.example.booking.entity.BookingPayment;
import com.example.booking.entity.Court;
import com.example.booking.exception.SlotAlreadyBookedException;
import com.example.booking.repository.BookingPaymentRepository;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.security.AppUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class BookingTxService {

    private final BookingRepository bookingRepo;
    private final BookingPaymentRepository paymentRepo;
    private final CourtRepository courtRepo;
    private final BookingTimePolicy timePolicy;

    @Transactional
    public Booking createBooking(BookingRequest r, AppUserPrincipal principal) {
        Court court = courtRepo.findById(r.courtId())
                .orElseThrow(() -> new NoSuchElementException("Court not found"));

        boolean isAdmin = principal != null && principal.isAdmin();
        timePolicy.validateCanBook(r.bookingDate(), r.startHour(), isAdmin);

        boolean taken = bookingRepo.existsByCourtIdAndBookingDateAndStartHourAndStatusIn(
                r.courtId(), r.bookingDate(), r.startHour(), BookingTimePolicy.ACTIVE_STATUSES);
        if (taken) {
            throw new SlotAlreadyBookedException("Khung giờ đã có người đặt");
        }

        String resolvedName = (r.userName() != null && !r.userName().isBlank())
                ? r.userName().trim()
                : (principal != null ? principal.getDisplayName() : "Khách");
        int price = court.getPricePerHour() != null ? court.getPricePerHour() : 80000;

        Booking saved = bookingRepo.save(Booking.builder()
                .courtId(r.courtId())
                .userId(principal != null ? principal.getUserId() : null)
                .userName(resolvedName)
                .userEmail(principal != null ? principal.getEmail() : null)
                .phone(r.phone() != null && !r.phone().isBlank() ? r.phone().trim() : null)
                .note(r.note() != null && !r.note().isBlank() ? r.note().trim() : null)
                .totalPrice(price)
                .bookingDate(r.bookingDate())
                .startHour(r.startHour())
                .status(isAdmin ? "CONFIRMED" : "PENDING")
                .build());

        LocalDateTime now = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        paymentRepo.save(BookingPayment.builder()
                .bookingId(saved.getId())
                .userId(saved.getUserId())
                .paymentMethod(isAdmin ? "CASH" : "VIETQR")
                .paymentStatus(isAdmin ? "VERIFIED" : "UNPAID")
                .amount(price)
                .transferCode(saved.getBookingCode())
                .paidAt(isAdmin ? now : null)
                .verifiedAt(isAdmin ? now : null)
                .verifiedBy(isAdmin && principal != null ? principal.getDisplayName() : null)
                .build());

        return saved;
    }
}
