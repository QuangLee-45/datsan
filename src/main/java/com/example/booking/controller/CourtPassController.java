package com.example.booking.controller;

import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;
import com.example.booking.entity.CourtPass;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtPassRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingEventBroker;
import com.example.booking.service.BookingTimePolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/pass-san")
@RequiredArgsConstructor
@Tag(name = "Pass San")
public class CourtPassController {

    private final CourtPassRepository passRepo;
    private final BookingRepository bookingRepo;
    private final CourtRepository courtRepo;
    private final VenueRepository venueRepo;
    private final BookingTimePolicy timePolicy;
    private final BookingEventBroker eventBroker;

    public record CreatePassRequest(Long bookingId, Integer passPrice, String phone, String note) {}
    public record ClaimPassRequest(String phone, String note) {}

    @GetMapping
    public List<Map<String, Object>> listPasses(@AuthenticationPrincipal AppUserPrincipal principal) {
        List<CourtPass> all = passRepo.findAllByOrderByCreatedAtDesc();
        Map<Long, Booking> bookingMap = bookingRepo.findAll().stream()
                .collect(Collectors.toMap(Booking::getId, Function.identity()));
        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));

        LocalDateTime nowVn = timePolicy.nowVn();
        Long viewerId = principal != null ? principal.getUserId() : null;
        boolean authenticated = principal != null;

        return all.stream()
                .filter(p -> !"CANCELLED".equals(p.getStatus()))
                .filter(p -> {
                    Booking b = bookingMap.get(p.getBookingId());
                    if (b == null) return false;
                    if ("OPEN".equals(p.getStatus())) {
                        if (!BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus())) return false;
                        LocalDateTime start = timePolicy.slotStart(b.getBookingDate(), b.getStartHour());
                        return !nowVn.isAfter(start);
                    }
                    return true;
                })
                .map(p -> toPassDto(p, bookingMap.get(p.getBookingId()), courtMap, venueMap, viewerId, authenticated))
                .toList();
    }

    @GetMapping("/my-eligible-bookings")
    public List<Map<String, Object>> myEligibleBookings(@AuthenticationPrincipal AppUserPrincipal principal) {
        Map<Long, Court> courtMap = courtRepo.findAll().stream()
                .collect(Collectors.toMap(Court::getId, Function.identity()));
        Map<Long, Venue> venueMap = venueRepo.findAll().stream()
                .collect(Collectors.toMap(Venue::getId, Function.identity()));

        Set<Long> alreadyOpenBookingIds = passRepo.findAllByOrderByCreatedAtDesc().stream()
                .filter(p -> "OPEN".equals(p.getStatus()))
                .map(CourtPass::getBookingId)
                .collect(Collectors.toSet());

        LocalDateTime nowVn = timePolicy.nowVn();
        List<Booking> mine = bookingRepo.findByUserIdOrderByBookingDateDescStartHourDesc(principal.getUserId());

        return mine.stream()
                .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus()))
                .filter(b -> !nowVn.isAfter(timePolicy.slotStart(b.getBookingDate(), b.getStartHour())))
                .filter(b -> !alreadyOpenBookingIds.contains(b.getId()))
                .map(b -> {
                    Court c = courtMap.get(b.getCourtId());
                    Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("bookingId", b.getId());
                    m.put("bookingCode", b.getBookingCode());
                    m.put("venueId", v != null ? v.getId() : (c != null ? c.getVenueId() : null));
                    m.put("venueName", v != null ? v.getName() : "Cụm sân");
                    m.put("courtId", b.getCourtId());
                    m.put("courtName", c != null ? c.getName() : "Sân #" + b.getCourtId());
                    m.put("address", v != null ? v.getAddress() : (c != null ? c.getLocation() : ""));
                    m.put("bookingDate", b.getBookingDate());
                    m.put("startHour", b.getStartHour());
                    m.put("totalPrice", b.getTotalPrice() != null ? b.getTotalPrice() : (c != null ? c.getPricePerHour() : 80000));
                    m.put("phone", b.getPhone());
                    m.put("status", b.getStatus());
                    return m;
                })
                .toList();
    }

    @PostMapping
    @Transactional
    public ResponseEntity<Map<String, Object>> createPass(
            @RequestBody CreatePassRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (req == null || req.bookingId() == null) {
            throw new IllegalArgumentException("Vui lòng chọn một lịch sân đã đặt để pass");
        }
        if (req.passPrice() == null || req.passPrice() < 0 || req.passPrice() > 5_000_000) {
            throw new IllegalArgumentException("Giá pass sân hợp lệ từ 0đ đến 5.000.000đ");
        }

        Booking b = bookingRepo.findById(req.bookingId())
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy đơn đặt sân #" + req.bookingId()));

        boolean isOwner = b.getUserId() != null && b.getUserId().equals(principal.getUserId());
        if (!isOwner && !principal.isAdmin()) {
            throw new AccessDeniedException("Bạn chỉ có thể pass lại lịch sân do chính mình đặt");
        }
        if (!BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus())) {
            throw new IllegalStateException("Không thể pass lịch sân đã bị huỷ");
        }
        LocalDateTime start = timePolicy.slotStart(b.getBookingDate(), b.getStartHour());
        if (timePolicy.nowVn().isAfter(start)) {
            throw new IllegalStateException("Không thể pass lịch sân đã qua giờ hoạt động");
        }
        if (passRepo.existsByBookingIdAndStatus(b.getId(), "OPEN")) {
            throw new IllegalStateException("Lịch sân này đang được đăng pass rồi");
        }

        Court c = courtRepo.findById(b.getCourtId()).orElse(null);
        Venue v = (c != null && c.getVenueId() != null) ? venueRepo.findById(c.getVenueId()).orElse(null) : null;
        int origPrice = b.getTotalPrice() != null ? b.getTotalPrice() : (c != null && c.getPricePerHour() != null ? c.getPricePerHour() : 80000);
        String phone = (req.phone() != null && !req.phone().isBlank()) ? req.phone().trim() : b.getPhone();

        CourtPass saved = passRepo.save(CourtPass.builder()
                .bookingId(b.getId())
                .sellerUserId(principal.getUserId())
                .sellerName(principal.getDisplayName())
                .sellerEmail(principal.getEmail())
                .sellerPhone(phone)
                .originalPrice(origPrice)
                .passPrice(req.passPrice())
                .note(req.note() != null && !req.note().isBlank() ? req.note().trim() : null)
                .status("OPEN")
                .build());

        eventBroker.publish("PASS_UPDATED", "Có tin Pass sân mới");
        Map<String, Object> dto = toPassDto(
                saved,
                b,
                c != null ? Map.of(c.getId(), c) : Map.of(),
                v != null ? Map.of(v.getId(), v) : Map.of(),
                principal.getUserId(),
                true
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(dto);
    }

    @PostMapping("/{id}/claim")
    @Transactional
    public Map<String, Object> claimPass(
            @PathVariable Long id,
            @RequestBody(required = false) ClaimPassRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        CourtPass pass = passRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy tin pass sân #" + id));
        if (!"OPEN".equals(pass.getStatus())) {
            throw new IllegalStateException("Suất pass sân này đã được nhận hoặc đã bị gỡ");
        }
        if (pass.getSellerUserId() != null && pass.getSellerUserId().equals(principal.getUserId())) {
            throw new IllegalArgumentException("Bạn không thể tự nhận tin pass sân của chính mình");
        }

        Booking b = bookingRepo.findById(pass.getBookingId())
                .orElseThrow(() -> new NoSuchElementException("Đơn đặt sân gốc không tồn tại"));
        if (!BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus())) {
            pass.setStatus("CANCELLED");
            passRepo.save(pass);
            throw new IllegalStateException("Đơn đặt sân gốc đã bị huỷ trước đó");
        }
        LocalDateTime start = timePolicy.slotStart(b.getBookingDate(), b.getStartHour());
        if (timePolicy.nowVn().isAfter(start)) {
            throw new IllegalStateException("Suất sân này đã qua giờ hoạt động");
        }

        // Transfer booking ownership to the buyer
        String prevSeller = pass.getSellerName();
        b.setUserId(principal.getUserId());
        b.setUserName(principal.getDisplayName());
        b.setUserEmail(principal.getEmail());
        if (req != null && req.phone() != null && !req.phone().isBlank()) {
            b.setPhone(req.phone().trim());
        }
        b.setTotalPrice(pass.getPassPrice());
        String extraNote = (req != null && req.note() != null && !req.note().isBlank()) ? " · " + req.note().trim() : "";
        b.setNote("Nhận pass sân từ " + prevSeller + extraNote);
        Booking savedBooking = bookingRepo.save(b);

        pass.setStatus("CLAIMED");
        pass.setBuyerUserId(principal.getUserId());
        pass.setBuyerName(principal.getDisplayName());
        pass.setBuyerEmail(principal.getEmail());
        pass.setClaimedAt(timePolicy.nowVn());
        CourtPass savedPass = passRepo.save(pass);

        eventBroker.publish("PASS_UPDATED", "Một suất Pass sân vừa được chuyển nhượng thành công");

        Court c = courtRepo.findById(savedBooking.getCourtId()).orElse(null);
        Venue v = (c != null && c.getVenueId() != null) ? venueRepo.findById(c.getVenueId()).orElse(null) : null;
        return toPassDto(
                savedPass,
                savedBooking,
                c != null ? Map.of(c.getId(), c) : Map.of(),
                v != null ? Map.of(v.getId(), v) : Map.of(),
                principal.getUserId(),
                true
        );
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> removePass(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        CourtPass pass = passRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy tin pass sân #" + id));
        boolean isSeller = pass.getSellerUserId() != null && pass.getSellerUserId().equals(principal.getUserId());
        if (!isSeller && !principal.isAdmin()) {
            throw new AccessDeniedException("Bạn chỉ có thể gỡ tin pass sân do chính mình đăng");
        }
        if ("CLAIMED".equals(pass.getStatus()) && !principal.isAdmin()) {
            throw new IllegalStateException("Tin pass sân này đã được người khác nhận chuyển nhượng");
        }
        pass.setStatus("CANCELLED");
        passRepo.save(pass);
        eventBroker.publish("PASS_UPDATED", "Một tin Pass sân vừa được gỡ");
        return ResponseEntity.noContent().build();
    }

    private Map<String, Object> toPassDto(
            CourtPass p,
            Booking b,
            Map<Long, Court> courtMap,
            Map<Long, Venue> venueMap,
            Long viewerId,
            boolean authenticated) {
        Court c = (b != null) ? courtMap.get(b.getCourtId()) : null;
        Venue v = (c != null && c.getVenueId() != null) ? venueMap.get(c.getVenueId()) : null;

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("bookingId", p.getBookingId());
        m.put("bookingCode", b != null ? b.getBookingCode() : null);
        m.put("bookingStatus", b != null ? b.getStatus() : null);
        m.put("venueId", v != null ? v.getId() : (c != null ? c.getVenueId() : null));
        m.put("venueName", v != null ? v.getName() : "Cụm sân");
        m.put("courtId", b != null ? b.getCourtId() : null);
        m.put("courtName", c != null ? c.getName() : (b != null ? "Sân #" + b.getCourtId() : "-"));
        m.put("address", v != null ? v.getAddress() : (c != null ? c.getLocation() : ""));
        m.put("latitude", v != null ? v.getLatitude() : (c != null ? c.getLatitude() : null));
        m.put("longitude", v != null ? v.getLongitude() : (c != null ? c.getLongitude() : null));
        m.put("bookingDate", b != null ? b.getBookingDate() : null);
        m.put("startHour", b != null ? b.getStartHour() : null);
        m.put("originalPrice", p.getOriginalPrice());
        m.put("passPrice", p.getPassPrice());
        m.put("note", p.getNote());
        m.put("status", p.getStatus());
        m.put("sellerUserId", p.getSellerUserId());
        m.put("sellerName", p.getSellerName());
        m.put("sellerPhone", authenticated ? p.getSellerPhone() : null);
        m.put("buyerUserId", p.getBuyerUserId());
        m.put("buyerName", p.getBuyerName());
        m.put("isMine", viewerId != null && (viewerId.equals(p.getSellerUserId()) || viewerId.equals(p.getBuyerUserId())));
        m.put("isSeller", viewerId != null && viewerId.equals(p.getSellerUserId()));
        m.put("createdAt", p.getCreatedAt());
        m.put("claimedAt", p.getClaimedAt());
        return m;
    }
}
