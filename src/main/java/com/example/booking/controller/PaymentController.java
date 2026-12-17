package com.example.booking.controller;

import com.example.booking.dto.BookingDetailDto;
import com.example.booking.entity.Booking;
import com.example.booking.entity.BookingPayment;
import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingPaymentRepository;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingEventBroker;
import com.example.booking.service.BookingTimePolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Tag(name = "Payments")
public class PaymentController {

    private final BookingRepository bookingRepo;
    private final BookingPaymentRepository paymentRepo;
    private final CourtRepository courtRepo;
    private final VenueRepository venueRepo;
    private final BookingEventBroker eventBroker;

    public record SubmitPaymentRequest(
            List<Long> bookingIds,
            String paymentMethod,
            String transferCode,
            String proofReference,
            String payerNote
    ) {}

    @PostMapping("/submit")
    @Transactional
    public Map<String, Object> submitPayment(
            @RequestBody SubmitPaymentRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (req == null || req.bookingIds() == null || req.bookingIds().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất một đơn đặt sân để thanh toán");
        }

        String method = normalizeMethod(req.paymentMethod());
        String cleanProof = req.proofReference() != null && !req.proofReference().isBlank()
                ? req.proofReference().trim()
                : null;
        if (cleanProof != null && cleanProof.length() > 200) {
            cleanProof = cleanProof.substring(0, 200);
        }
        String cleanNote = req.payerNote() != null && !req.payerNote().isBlank()
                ? req.payerNote().trim()
                : null;
        if (cleanNote != null && cleanNote.length() > 300) {
            cleanNote = cleanNote.substring(0, 300);
        }
        String requestedTransferCode = req.transferCode() != null && !req.transferCode().isBlank()
                ? req.transferCode().trim()
                : null;

        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));

        LocalDateTime now = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        List<BookingDetailDto> updatedDtos = new ArrayList<>();

        for (Long bookingId : req.bookingIds()) {
            if (bookingId == null) {
                continue;
            }
            Booking b = bookingRepo.findById(bookingId)
                    .orElseThrow(() -> new NoSuchElementException("Không tìm thấy đơn đặt sân #" + bookingId));
            boolean isOwner = principal != null && b.getUserId() != null && b.getUserId().equals(principal.getUserId());
            boolean isAdmin = principal != null && principal.isAdmin();
            if (!isOwner && !isAdmin) {
                throw new AccessDeniedException("Bạn không có quyền thanh toán cho đơn #" + bookingId);
            }
            if ("CANCELLED".equals(b.getStatus())) {
                throw new IllegalStateException("Đơn " + (b.getBookingCode() != null ? b.getBookingCode() : "#" + b.getId()) + " đã bị huỷ");
            }

            Court c = courtMap.get(b.getCourtId());
            Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;
            int amount = b.getTotalPrice() != null ? b.getTotalPrice() : (c != null && c.getPricePerHour() != null ? c.getPricePerHour() : 80000);

            BookingPayment payment = paymentRepo.findByBookingId(b.getId())
                    .orElseGet(() -> BookingPayment.builder()
                            .bookingId(b.getId())
                            .userId(b.getUserId())
                            .amount(amount)
                            .build());

            payment.setPaymentMethod(method);
            payment.setAmount(amount);
            payment.setTransferCode(requestedTransferCode != null ? requestedTransferCode : b.getBookingCode());
            payment.setProofReference(cleanProof);
            payment.setPayerNote(cleanNote);
            payment.setPaidAt(now);

            if ("CONFIRMED".equals(b.getStatus())) {
                payment.setPaymentStatus("VERIFIED");
                if (payment.getVerifiedAt() == null) {
                    payment.setVerifiedAt(now);
                }
            } else {
                payment.setPaymentStatus("CASH".equals(method) ? "PAY_AT_VENUE_PENDING" : "PAID_WAITING_ADMIN");
            }

            BookingPayment savedPayment = paymentRepo.save(payment);
            updatedDtos.add(BookingDetailDto.from(b, c, v, savedPayment));
        }

        eventBroker.publish(
                "PAYMENT_SUBMITTED",
                "CASH".equals(method)
                        ? "Có đơn đặt sân mới chọn thanh toán tại sân — chờ Admin duyệt"
                        : "Khách vừa gửi thanh toán — đang chờ Admin chấp nhận sân"
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ok", true);
        result.put("bookings", updatedDtos);
        return result;
    }

    @GetMapping("/batch-status")
    public List<BookingDetailDto> batchStatus(
            @RequestParam List<Long> bookingIds,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (bookingIds == null || bookingIds.isEmpty()) {
            return List.of();
        }
        List<Booking> bookings = bookingRepo.findAllById(bookingIds);
        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));
        Map<Long, BookingPayment> paymentMap = paymentRepo.findByBookingIdIn(bookingIds).stream()
                .collect(Collectors.toMap(BookingPayment::getBookingId, Function.identity(), (a, b) -> b));

        boolean isAdmin = principal != null && principal.isAdmin();
        return bookings.stream()
                .filter(b -> isAdmin || (principal != null && principal.getUserId().equals(b.getUserId())))
                .map(b -> {
                    Court c = courtMap.get(b.getCourtId());
                    Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;
                    return BookingDetailDto.from(b, c, v, paymentMap.get(b.getId()));
                })
                .toList();
    }

    private String normalizeMethod(String raw) {
        if (raw == null || raw.isBlank()) {
            return "VIETQR";
        }
        String up = raw.trim().toUpperCase(Locale.ROOT);
        if ("MOMO".equals(up) || "CASH".equals(up) || "VIETQR".equals(up)) {
            return up;
        }
        return "VIETQR";
    }
}
