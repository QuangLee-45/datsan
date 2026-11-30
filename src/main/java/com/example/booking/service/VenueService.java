package com.example.booking.service;

import com.example.booking.dto.CourtScheduleResponse;
import com.example.booking.dto.VenueScheduleResponse;
import com.example.booking.dto.VenueSummaryDto;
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
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class VenueService {

    private final VenueRepository venueRepo;
    private final CourtRepository courtRepo;
    private final BookingRepository bookingRepo;
    private final CourtService courtService;

    public List<VenueSummaryDto> listVenues(LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now(BookingTimePolicy.VN_ZONE);
        LocalDate today = LocalDate.now(BookingTimePolicy.VN_ZONE);
        int currentHour = LocalTime.now(BookingTimePolicy.VN_ZONE).getHour();

        List<Venue> venues = venueRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        List<Court> allCourts = courtRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        Map<Long, List<Court>> courtsByVenue = allCourts.stream()
                .filter(c -> c.getVenueId() != null)
                .collect(Collectors.groupingBy(Court::getVenueId));

        Map<Long, Set<Integer>> bookedHoursByCourt = bookingRepo.findByBookingDateOrderByStartHourAsc(targetDate)
                .stream()
                .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus()))
                .collect(Collectors.groupingBy(
                        Booking::getCourtId,
                        Collectors.mapping(Booking::getStartHour, Collectors.toSet())
                ));

        return venues.stream().map(v -> {
            List<Court> courts = courtsByVenue.getOrDefault(v.getId(), List.of());
            int minPrice = courts.stream()
                    .mapToInt(c -> c.getPricePerHour() != null ? c.getPricePerHour() : 80000)
                    .min().orElse(0);
            int maxPrice = courts.stream()
                    .mapToInt(c -> c.getPricePerHour() != null ? c.getPricePerHour() : 80000)
                    .max().orElse(0);

            int totalSlots = courts.size() * 16;
            int freeSlots = 0;
            for (Court c : courts) {
                Set<Integer> taken = bookedHoursByCourt.getOrDefault(c.getId(), Set.of());
                for (int h = 6; h < 22; h++) {
                    boolean past = targetDate.isBefore(today) || (targetDate.equals(today) && h <= currentHour);
                    if (!past && !taken.contains(h)) {
                        freeSlots++;
                    }
                }
            }
            return new VenueSummaryDto(v, courts.size(), minPrice, maxPrice, freeSlots, totalSlots);
        }).toList();
    }

    public VenueScheduleResponse schedule(Long venueId, LocalDate date, AppUserPrincipal principal) {
        Venue venue = venueRepo.findById(venueId)
                .orElseThrow(() -> new NoSuchElementException("Venue not found"));
        List<Court> venueCourts = courtRepo.findByVenueIdOrderByIdAsc(venueId);
        List<CourtScheduleResponse> courtSchedules = courtService.buildCourtSchedules(venueCourts, date, principal);
        return new VenueScheduleResponse(venue, courtSchedules);
    }

    @Transactional
    public Venue create(Venue v) {
        return venueRepo.save(v);
    }

    @Transactional
    public Venue update(Long id, Venue input) {
        Venue existing = venueRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Venue not found"));
        if (input.getName() != null && !input.getName().isBlank()) {
            existing.setName(input.getName().trim());
        }
        if (input.getAddress() != null) {
            existing.setAddress(input.getAddress().trim());
        }
        if (input.getOpenHours() != null && !input.getOpenHours().isBlank()) {
            existing.setOpenHours(input.getOpenHours().trim());
        }
        existing.setLatitude(input.getLatitude());
        existing.setLongitude(input.getLongitude());
        existing.setGoogleMapsUrl(input.getGoogleMapsUrl());
        return venueRepo.save(existing);
    }

    @Transactional
    public void delete(Long id) {
        if (!venueRepo.existsById(id)) {
            throw new NoSuchElementException("Venue not found");
        }
        if (courtRepo.existsByVenueId(id)) {
            throw new IllegalStateException("Không thể xoá cụm sân đang có sân con. Hãy xoá hết sân con trước.");
        }
        venueRepo.deleteById(id);
    }
}
