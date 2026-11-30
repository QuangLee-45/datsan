package com.example.booking.config;

import com.example.booking.entity.Court;
import com.example.booking.entity.User;
import com.example.booking.entity.Venue;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.UserRepository;
import com.example.booking.repository.VenueRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements ApplicationRunner {

    private final UserRepository userRepo;
    private final VenueRepository venueRepo;
    private final CourtRepository courtRepo;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        log.info("DataSeeder starting...");
        seedUserIfAbsent("admin@datsan.vn", "Quản trị viên Sân Cầu Lông", "Admin@123", "ADMIN");
        seedUserIfAbsent("demo.user@gmail.com", "Người chơi Demo", "User@123", "USER");

        List<Venue> venues = ensureVenues();
        migrateUnassignedCourts(venues);
        ensureVenueCourts(venues.get(0), new int[]{80000, 80000, 90000, 100000});
        ensureVenueCourts(venues.get(1), new int[]{80000, 80000, 100000});
        ensureVenueCourts(venues.get(2), new int[]{90000, 100000, 110000});
        ensureVenueCourts(venues.get(3), new int[]{100000, 100000, 120000});
        log.info("DataSeeder completed ({} venues)", venues.size());
    }

    private void seedUserIfAbsent(String email, String name, String rawPassword, String role) {
        if (!userRepo.existsByEmailIgnoreCase(email)) {
            userRepo.save(User.builder()
                    .email(email)
                    .name(name)
                    .passwordHash(passwordEncoder.encode(rawPassword))
                    .role(role)
                    .build());
        }
    }

    private List<Venue> ensureVenues() {
        List<Venue> existing = venueRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        if (!existing.isEmpty()) {
            return existing;
        }
        return venueRepo.saveAll(List.of(
                Venue.builder()
                        .name("Cụm sân Cầu lông Phú Thọ")
                        .address("219 Lý Thường Kiệt, Quận 11, TP.HCM")
                        .openHours("06:00 - 22:00")
                        .latitude(10.7688)
                        .longitude(106.6573)
                        .build(),
                Venue.builder()
                        .name("Cụm sân Cầu lông Tiên Sơn")
                        .address("Phan Đăng Lưu, Hải Châu, Đà Nẵng")
                        .openHours("06:00 - 22:00")
                        .latitude(16.0319)
                        .longitude(108.2239)
                        .build(),
                Venue.builder()
                        .name("Cụm sân Cầu lông Cầu Giấy")
                        .address("35 Trần Quý Kiên, Cầu Giấy, Hà Nội")
                        .openHours("06:00 - 22:00")
                        .latitude(21.0338)
                        .longitude(105.7941)
                        .build(),
                Venue.builder()
                        .name("Cụm sân Cầu lông Nguyễn Du")
                        .address("116 Nguyễn Du, Quận 1, TP.HCM")
                        .openHours("06:00 - 22:00")
                        .latitude(10.7745)
                        .longitude(106.6930)
                        .build()
        ));
    }

    private void migrateUnassignedCourts(List<Venue> venues) {
        List<Court> all = courtRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        for (Court c : all) {
            if (c.getVenueId() != null) {
                continue;
            }
            String loc = (c.getLocation() != null ? c.getLocation() : "").toLowerCase();
            String name = (c.getName() != null ? c.getName() : "").toLowerCase();
            Venue target = venues.get(0);
            if (loc.contains("tiên sơn") || name.equals("sân 2")) {
                target = venues.get(1);
            } else if (loc.contains("cầu giấy") || name.equals("sân 3")) {
                target = venues.get(2);
            } else if (loc.contains("nguyễn du") || name.equals("sân 4")) {
                target = venues.get(3);
            }
            c.setVenueId(target.getId());
            if (courtRepo.findByVenueIdOrderByIdAsc(target.getId()).isEmpty()) {
                c.setName("Sân 1");
            }
            c.setLocation(target.getAddress());
            c.setLatitude(target.getLatitude());
            c.setLongitude(target.getLongitude());
            c.setGoogleMapsUrl(target.getGoogleMapsUrl());
            courtRepo.save(c);
        }
    }

    private void ensureVenueCourts(Venue venue, int[] prices) {
        List<Court> existing = courtRepo.findByVenueIdOrderByIdAsc(venue.getId());
        Set<String> existingNames = existing.stream()
                .map(c -> c.getName() != null ? c.getName().trim().toLowerCase() : "")
                .collect(Collectors.toSet());

        for (int i = 0; i < prices.length; i++) {
            String courtName = "Sân " + (i + 1);
            if (!existingNames.contains(courtName.toLowerCase())) {
                courtRepo.save(Court.builder()
                        .venueId(venue.getId())
                        .name(courtName)
                        .location(venue.getAddress())
                        .pricePerHour(prices[i])
                        .latitude(venue.getLatitude())
                        .longitude(venue.getLongitude())
                        .googleMapsUrl(venue.getGoogleMapsUrl())
                        .build());
            }
        }
    }
}
