package com.example.booking.service;

import com.example.booking.dto.CourtScheduleResponse;
import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.security.AppUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourtService {

    private final CourtRepository courtRepo;
    private final BookingRepository bookingRepo;
    private final VenueRepository venueRepo;

    @Transactional
    public Court create(Court c) {
        if (c.getVenueId() != null) {
            Venue venue = venueRepo.findById(c.getVenueId())
                    .orElseThrow(() -> new NoSuchElementException("Venue not found"));
            if (c.getLocation() == null || c.getLocation().isBlank()) {
                c.setLocation(venue.getAddress());
            }
            if (c.getLatitude() == null) c.setLatitude(venue.getLatitude());
            if (c.getLongitude() == null) c.setLongitude(venue.getLongitude());
            if (c.getGoogleMapsUrl() == null || c.getGoogleMapsUrl().isBlank()) {
                c.setGoogleMapsUrl(venue.getGoogleMapsUrl());
            }
        }
        return courtRepo.save(c);
    }

    @Transactional
    public Court update(Long id, Court input) {
        Court existing = courtRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Court not found"));
        if (input.getVenueId() != null) {
            venueRepo.findById(input.getVenueId())
                    .orElseThrow(() -> new NoSuchElementException("Venue not found"));
            existing.setVenueId(input.getVenueId());
        }
        if (input.getName() != null && !input.getName().isBlank()) {
            existing.setName(input.getName().trim());
        }
        if (input.getLocation() != null) {
            existing.setLocation(input.getLocation().trim());
        }
        if (input.getPricePerHour() != null) {
            if (input.getPricePerHour() < 10000) {
                throw new IllegalArgumentException("Giá sân phải từ 10.000đ/giờ trở lên");
            }
            existing.setPricePerHour(input.getPricePerHour());
        }
        existing.setLatitude(input.getLatitude());
        existing.setLongitude(input.getLongitude());
        existing.setGoogleMapsUrl(input.getGoogleMapsUrl());
        return courtRepo.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        if (!courtRepo.existsById(id)) {
            throw new NoSuchElementException("Court not found");
        }
        if (bookingRepo.existsByCourtId(id)) {
            throw new IllegalStateException("Không thể xoá sân đang có lịch đặt");
        }
        courtRepo.deleteById(id);
    }

    public List<Court> findAll() {
        return courtRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    /** Returns map of hour (6..21) -> true if free */
    public Map<Integer, Boolean> slots(Long courtId, LocalDate date) {
        if (!courtRepo.existsById(courtId)) {
            throw new NoSuchElementException("Court not found");
        }
        Set<Integer> taken = bookingRepo
                .findByCourtIdAndBookingDateAndStatusIn(courtId, date, BookingTimePolicy.ACTIVE_STATUSES)
                .stream()
                .map(Booking::getStartHour)
                .collect(Collectors.toSet());

        return buildSlotMap(taken);
    }

    /** Batch schedule for all courts on a given date with role-based privacy masking */
    public List<CourtScheduleResponse> schedule(LocalDate date, AppUserPrincipal principal) {
        return buildCourtSchedules(findAll(), date, principal);
    }

    /** Shared builder for per-venue and global court schedules with role-based privacy masking */
    public List<CourtScheduleResponse> buildCourtSchedules(List<Court> courts, LocalDate date, AppUserPrincipal principal) {
        Map<Long, List<Booking>> byCourt = bookingRepo.findByBookingDateOrderByStartHourAsc(date)
                .stream()
                .collect(Collectors.groupingBy(Booking::getCourtId));

        boolean isAdmin = principal != null && principal.isAdmin();
        Long viewerId = principal != null ? principal.getUserId() : null;

        return courts.stream().map(court -> {
            List<Booking> rawBookings = byCourt.getOrDefault(court.getId(), List.of());
            Set<Integer> taken = rawBookings.stream()
                    .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus()))
                    .map(Booking::getStartHour)
                    .collect(Collectors.toSet());

            List<Booking> visibleBookings = rawBookings.stream()
                    .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus()))
                    .map(b -> sanitizeForViewer(b, isAdmin, viewerId))
                    .toList();

            return new CourtScheduleResponse(court, buildSlotMap(taken), visibleBookings);
        }).toList();
    }

    private Booking sanitizeForViewer(Booking b, boolean isAdmin, Long viewerId) {
        boolean isOwner = viewerId != null && b.getUserId() != null && b.getUserId().equals(viewerId);
        if (isAdmin || isOwner) {
            return b;
        }
        return Booking.builder()
                .id(b.getId())
                .courtId(b.getCourtId())
                .bookingDate(b.getBookingDate())
                .startHour(b.getStartHour())
                .status(b.getStatus())
                .userName("Đã đặt")
                .build();
    }

    private Map<Integer, Boolean> buildSlotMap(Set<Integer> taken) {
        Map<Integer, Boolean> result = new LinkedHashMap<>();
        for (int h = 6; h < 22; h++) {
            result.put(h, !taken.contains(h));
        }
        return result;
    }
}
