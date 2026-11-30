package com.example.booking.controller;

import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.service.BookingEventBroker;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/pricing")
@RequiredArgsConstructor
@Tag(name = "Admin Pricing")
public class AdminPricingController {

    private static final int MIN_PRICE = 10_000;
    private static final int MAX_PRICE = 5_000_000;

    private final VenueRepository venueRepo;
    private final CourtRepository courtRepo;
    private final BookingEventBroker eventBroker;

    public record PriceUpdateRequest(Integer pricePerHour) {}
    public record BatchPriceItem(Long courtId, Integer pricePerHour) {}
    public record BatchPriceRequest(List<BatchPriceItem> items) {}

    @GetMapping
    public List<Map<String, Object>> listPricing() {
        List<Venue> venues = venueRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        List<Court> allCourts = courtRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        Map<Long, List<Court>> courtsByVenue = allCourts.stream()
                .filter(c -> c.getVenueId() != null)
                .collect(Collectors.groupingBy(Court::getVenueId));

        List<Map<String, Object>> result = new ArrayList<>();
        for (Venue v : venues) {
            List<Court> courts = courtsByVenue.getOrDefault(v.getId(), List.of());
            int minPrice = courts.stream()
                    .mapToInt(c -> c.getPricePerHour() != null ? c.getPricePerHour() : 80000)
                    .min().orElse(0);
            int maxPrice = courts.stream()
                    .mapToInt(c -> c.getPricePerHour() != null ? c.getPricePerHour() : 80000)
                    .max().orElse(0);

            List<Map<String, Object>> courtRows = courts.stream().map(c -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", c.getId());
                m.put("name", c.getName());
                m.put("pricePerHour", c.getPricePerHour());
                return m;
            }).toList();

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("venueId", v.getId());
            row.put("venueName", v.getName());
            row.put("address", v.getAddress());
            row.put("openHours", v.getOpenHours());
            row.put("minPrice", minPrice);
            row.put("maxPrice", maxPrice);
            row.put("courts", courtRows);
            result.add(row);
        }
        return result;
    }

    @PutMapping("/courts/{courtId}")
    @Transactional
    public Court updateCourtPrice(@PathVariable Long courtId, @RequestBody PriceUpdateRequest req) {
        int price = validatePrice(req != null ? req.pricePerHour() : null);
        Court court = courtRepo.findById(courtId)
                .orElseThrow(() -> new NoSuchElementException("Court not found"));
        court.setPricePerHour(price);
        Court saved = courtRepo.save(court);
        eventBroker.publish("PRICING_UPDATED", "Admin vừa cập nhật bảng giá sân");
        return saved;
    }

    @PutMapping("/venues/{venueId}")
    @Transactional
    public List<Court> updateVenueUniformPrice(@PathVariable Long venueId, @RequestBody PriceUpdateRequest req) {
        int price = validatePrice(req != null ? req.pricePerHour() : null);
        if (!venueRepo.existsById(venueId)) {
            throw new NoSuchElementException("Venue not found");
        }
        List<Court> courts = courtRepo.findByVenueIdOrderByIdAsc(venueId);
        for (Court c : courts) {
            c.setPricePerHour(price);
        }
        List<Court> saved = courtRepo.saveAll(courts);
        eventBroker.publish("PRICING_UPDATED", "Admin vừa cập nhật bảng giá cụm sân");
        return saved;
    }

    @PutMapping("/batch")
    @Transactional
    public Map<String, Object> batchUpdate(@RequestBody BatchPriceRequest req) {
        if (req == null || req.items() == null || req.items().isEmpty()) {
            throw new IllegalArgumentException("Danh sách cập nhật giá không được trống");
        }
        for (BatchPriceItem item : req.items()) {
            if (item.courtId() == null) {
                throw new IllegalArgumentException("Thiếu mã sân cần cập nhật giá");
            }
            validatePrice(item.pricePerHour());
        }
        List<Court> updated = new ArrayList<>();
        for (BatchPriceItem item : req.items()) {
            Court court = courtRepo.findById(item.courtId())
                    .orElseThrow(() -> new NoSuchElementException("Court not found: #" + item.courtId()));
            court.setPricePerHour(item.pricePerHour());
            updated.add(courtRepo.save(court));
        }
        eventBroker.publish("PRICING_UPDATED", "Admin vừa lưu bảng giá mới");
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("updatedCount", updated.size());
        resp.put("courts", updated);
        return resp;
    }

    private int validatePrice(Integer price) {
        if (price == null || price < MIN_PRICE || price > MAX_PRICE) {
            throw new IllegalArgumentException("Giá sân mỗi giờ phải từ 10.000đ đến 5.000.000đ");
        }
        return price;
    }
}
