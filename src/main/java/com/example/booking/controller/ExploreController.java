package com.example.booking.controller;

import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;
import com.example.booking.entity.ExploreItem;
import com.example.booking.entity.ExploreRegistration;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.ExploreItemRepository;
import com.example.booking.repository.ExploreRegistrationRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingEventBroker;
import com.example.booking.service.BookingTimePolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/explore")
@RequiredArgsConstructor
@Tag(name = "Explore")
public class ExploreController {

    private final ExploreItemRepository itemRepo;
    private final ExploreRegistrationRepository regRepo;
    private final VenueRepository venueRepo;
    private final CourtRepository courtRepo;
    private final BookingRepository bookingRepo;
    private final BookingEventBroker eventBroker;

    public record RegisterRequest(String phone, String note) {}
    public record PassSanRequest(
            String title,
            String venueName,
            String address,
            String city,
            String sport,
            String courtInfo,
            LocalDate eventDate,
            String startTime,
            String endTime,
            Integer price,
            String phone,
            String subtitle
    ) {}

    @GetMapping
    public List<Map<String, Object>> listItems(
            @RequestParam(required = false) String category,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        List<ExploreItem> items = (category != null && !category.isBlank())
                ? itemRepo.findByCategoryOrderByIdAsc(category.trim().toUpperCase())
                : itemRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));

        List<ExploreRegistration> allRegs = regRepo.findAll();
        Map<Long, Long> regCountByItem = allRegs.stream()
                .collect(Collectors.groupingBy(ExploreRegistration::getItemId, Collectors.counting()));

        Set<Long> myItemIds = (principal != null && principal.getUserId() != null)
                ? allRegs.stream()
                        .filter(r -> principal.getUserId().equals(r.getUserId()))
                        .map(ExploreRegistration::getItemId)
                        .collect(Collectors.toSet())
                : Set.of();

        return items.stream().map(it -> {
            long extra = regCountByItem.getOrDefault(it.getId(), 0L);
            int max = it.getMaxSpots() != null ? it.getMaxSpots() : 0;
            int base = it.getBaseBooked() != null ? it.getBaseBooked() : 0;
            long booked = base + extra;
            long remaining = max > 0 ? Math.max(0L, max - booked) : 99L;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", it.getId());
            m.put("category", it.getCategory());
            m.put("title", it.getTitle());
            m.put("subtitle", it.getSubtitle());
            m.put("venueId", it.getVenueId());
            m.put("venueName", it.getVenueName());
            m.put("address", it.getAddress());
            m.put("city", it.getCity());
            m.put("latitude", it.getLatitude());
            m.put("longitude", it.getLongitude());
            m.put("sport", it.getSport());
            m.put("tagLabel", it.getTagLabel());
            m.put("skillLevel", it.getSkillLevel());
            m.put("courtInfo", it.getCourtInfo());
            m.put("eventDate", it.getEventDate());
            m.put("startTime", it.getStartTime());
            m.put("endTime", it.getEndTime());
            m.put("timeOfDay", it.getTimeOfDay());
            m.put("price", it.getPrice());
            m.put("originalPrice", it.getOriginalPrice());
            m.put("priceUnit", it.getPriceUnit());
            m.put("maxSpots", max);
            m.put("bookedSpots", booked);
            m.put("remainingSpots", remaining);
            m.put("perks", it.getPerks());
            m.put("coachOrHost", it.getCoachOrHost());
            m.put("phone", it.getPhone());
            m.put("durationText", it.getDurationText());
            m.put("salePeriod", it.getSalePeriod());
            m.put("registered", myItemIds.contains(it.getId()));
            m.put("createdAt", it.getCreatedAt());
            return m;
        }).toList();
    }

    @GetMapping("/announcements")
    public List<Map<String, Object>> liveOpenCourtAnnouncements() {
        LocalDate today = LocalDate.now(BookingTimePolicy.VN_ZONE);
        int currentHour = LocalTime.now(BookingTimePolicy.VN_ZONE).getHour();

        List<Venue> venues = venueRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        List<Court> allCourts = courtRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        Map<Long, List<Court>> courtsByVenue = allCourts.stream()
                .filter(c -> c.getVenueId() != null)
                .collect(Collectors.groupingBy(Court::getVenueId));

        Map<Long, Set<Integer>> bookedByCourt = bookingRepo.findByBookingDateOrderByStartHourAsc(today)
                .stream()
                .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus()))
                .collect(Collectors.groupingBy(
                        Booking::getCourtId,
                        Collectors.mapping(Booking::getStartHour, Collectors.toSet())
                ));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Venue v : venues) {
            List<Court> courts = courtsByVenue.getOrDefault(v.getId(), List.of());
            List<Map<String, Object>> courtSlots = new ArrayList<>();
            for (Court c : courts) {
                Set<Integer> taken = bookedByCourt.getOrDefault(c.getId(), Set.of());
                List<Integer> openHours = new ArrayList<>();
                for (int h = 6; h < 22; h++) {
                    if (h > currentHour && !taken.contains(h)) {
                        openHours.add(h);
                    }
                }
                if (!openHours.isEmpty()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("courtId", c.getId());
                    row.put("courtName", c.getName());
                    row.put("rangesText", compressRanges(openHours));
                    row.put("openHoursCount", openHours.size());
                    courtSlots.add(row);
                }
            }

            if (!courtSlots.isEmpty()) {
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("venueId", v.getId());
                item.put("venueName", v.getName());
                item.put("address", v.getAddress());
                item.put("latitude", v.getLatitude());
                item.put("longitude", v.getLongitude());
                item.put("date", today);
                item.put("courtSlots", courtSlots);
                result.add(item);
            }
        }
        return result;
    }

    @PostMapping("/items/{id}/register")
    @Transactional
    public ResponseEntity<ExploreRegistration> register(
            @PathVariable Long id,
            @RequestBody(required = false) RegisterRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        ExploreItem item = itemRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy mục #" + id));

        var existing = regRepo.findByItemIdAndUserId(id, principal.getUserId());
        if (existing.isPresent()) {
            return ResponseEntity.status(HttpStatus.CREATED).body(existing.get());
        }

        int max = item.getMaxSpots() != null ? item.getMaxSpots() : 0;
        if (max > 0) {
            long extra = regRepo.findAll().stream().filter(r -> id.equals(r.getItemId())).count();
            long booked = (item.getBaseBooked() != null ? item.getBaseBooked() : 0) + extra;
            if (booked >= max) {
                throw new IllegalStateException("Buổi chơi / gói này đã hết chỗ");
            }
        }

        ExploreRegistration saved = regRepo.save(ExploreRegistration.builder()
                .itemId(id)
                .userId(principal.getUserId())
                .userName(principal.getDisplayName())
                .userEmail(principal.getEmail())
                .phone(req != null && req.phone() != null && !req.phone().isBlank() ? req.phone().trim() : null)
                .note(req != null && req.note() != null && !req.note().isBlank() ? req.note().trim() : null)
                .build());
        eventBroker.publish("EXPLORE_UPDATED", "Có lượt đăng ký mới tại Khám phá");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @DeleteMapping("/items/{id}/register")
    @Transactional
    public ResponseEntity<Void> cancelRegistration(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        ExploreRegistration reg = regRepo.findByItemIdAndUserId(id, principal.getUserId())
                .orElseThrow(() -> new NoSuchElementException("Bạn chưa đăng ký mục này"));
        regRepo.delete(reg);
        eventBroker.publish("EXPLORE_UPDATED", "Có lượt huỷ đăng ký tại Khám phá");
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/pass-san")
    @Transactional
    public ResponseEntity<ExploreItem> createPassSan(
            @RequestBody PassSanRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (req == null || req.title() == null || req.title().isBlank()
                || req.venueName() == null || req.venueName().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập tiêu đề và tên sân pass lại");
        }
        ExploreItem saved = itemRepo.save(ExploreItem.builder()
                .category("PASS_SAN")
                .title(req.title().trim())
                .subtitle(req.subtitle() != null && !req.subtitle().isBlank()
                        ? req.subtitle().trim()
                        : "Nhượng lại suất sân giá tốt")
                .venueName(req.venueName().trim())
                .address(req.address() != null ? req.address().trim() : "")
                .city(req.city() != null && !req.city().isBlank() ? req.city().trim() : "Đà Nẵng")
                .sport(req.sport() != null && !req.sport().isBlank() ? req.sport().trim() : "Cầu lông")
                .tagLabel("Pass sân")
                .courtInfo(req.courtInfo() != null && !req.courtInfo().isBlank() ? req.courtInfo().trim() : "Sân 1")
                .eventDate(req.eventDate() != null ? req.eventDate() : LocalDate.now(BookingTimePolicy.VN_ZONE))
                .startTime(req.startTime() != null && !req.startTime().isBlank() ? req.startTime().trim() : "18:00")
                .endTime(req.endTime() != null && !req.endTime().isBlank() ? req.endTime().trim() : "20:00")
                .price(req.price() != null ? req.price() : 70000)
                .priceUnit("suất")
                .maxSpots(1)
                .baseBooked(0)
                .coachOrHost(principal.getDisplayName())
                .phone(req.phone() != null ? req.phone().trim() : "")
                .build());
        eventBroker.publish("EXPLORE_UPDATED", "Có bài đăng Pass sân mới");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @DeleteMapping("/items/{id}")
    @Transactional
    public ResponseEntity<Void> deleteItem(@PathVariable Long id) {
        if (!itemRepo.existsById(id)) {
            throw new NoSuchElementException("Không tìm thấy mục #" + id);
        }
        itemRepo.deleteById(id);
        eventBroker.publish("EXPLORE_UPDATED", "Admin vừa xoá mục Khám phá");
        return ResponseEntity.noContent().build();
    }

    private static String compressRanges(List<Integer> hours) {
        List<String> parts = new ArrayList<>();
        int start = hours.get(0);
        int prev = start;
        for (int i = 1; i < hours.size(); i++) {
            int h = hours.get(i);
            if (h == prev + 1) {
                prev = h;
            } else {
                parts.add(String.format("%02d:00 - %02d:00", start, prev + 1));
                start = prev = h;
            }
        }
        parts.add(String.format("%02d:00 - %02d:00", start, prev + 1));
        return String.join(", ", parts);
    }
}
