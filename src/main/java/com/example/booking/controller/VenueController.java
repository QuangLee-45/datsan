package com.example.booking.controller;

import com.example.booking.dto.NearbyMapVenueDto;
import com.example.booking.dto.PartnerSyncRequest;
import com.example.booking.dto.VenueScheduleResponse;
import com.example.booking.dto.VenueSummaryDto;
import com.example.booking.entity.Venue;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingEventBroker;
import com.example.booking.service.NearbyMapVenueService;
import com.example.booking.service.VenueService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/venues")
@RequiredArgsConstructor
@Tag(name = "Venues")
public class VenueController {

    private final VenueService venueService;
    private final NearbyMapVenueService nearbyMapVenueService;
    private final BookingEventBroker eventBroker;

    @GetMapping
    public List<VenueSummaryDto> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return venueService.listVenues(date);
    }

    @GetMapping("/nearby-map")
    public List<NearbyMapVenueDto> nearbyMap(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "25") double radiusKm,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return nearbyMapVenueService.findNearby(lat, lng, radiusKm, date);
    }

    @PostMapping("/partner-sync")
    public Venue syncPartner(@Valid @RequestBody PartnerSyncRequest req) {
        Venue synced = nearbyMapVenueService.syncPartnerVenue(req);
        eventBroker.publish("CATALOG_UPDATED", "Đã đồng bộ cụm sân mới");
        return synced;
    }

    @GetMapping("/{id}/schedule")
    public VenueScheduleResponse schedule(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return venueService.schedule(id, date, principal);
    }

    @PostMapping
    public Venue create(@RequestBody Venue venue) {
        Venue saved = venueService.create(venue);
        eventBroker.publish("CATALOG_UPDATED", "Admin vừa thêm cụm sân mới");
        return saved;
    }

    @PutMapping("/{id}")
    public Venue update(@PathVariable Long id, @RequestBody Venue venue) {
        Venue saved = venueService.update(id, venue);
        eventBroker.publish("CATALOG_UPDATED", "Admin vừa cập nhật cụm sân");
        return saved;
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        venueService.delete(id);
        eventBroker.publish("CATALOG_UPDATED", "Admin vừa xoá một cụm sân");
        return ResponseEntity.noContent().build();
    }
}
