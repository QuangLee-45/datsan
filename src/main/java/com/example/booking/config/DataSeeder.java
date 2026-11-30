package com.example.booking.config;

import com.example.booking.entity.Club;
import com.example.booking.entity.Court;
import com.example.booking.entity.User;
import com.example.booking.entity.Venue;
import com.example.booking.repository.ClubRepository;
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
    private final ClubRepository clubRepo;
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
        ensureClubs();
        log.info("DataSeeder completed ({} venues, {} clubs)", venues.size(), clubRepo.count());
    }

    private void ensureClubs() {
        if (clubRepo.count() > 0) {
            return;
        }
        clubRepo.saveAll(List.of(
                Club.builder()
                        .name("CLB Sức Trẻ - Hòa Xuân - Đà Nẵng")
                        .sport("Cầu lông")
                        .venueName("Sân cầu lông Eleven")
                        .address("184 Phan Triêm, Hòa Xuân, Cẩm Lệ, Đà Nẵng")
                        .city("Đà Nẵng")
                        .latitude(16.0031)
                        .longitude(108.2225)
                        .scheduleText("T2, T4, T6 | 17:30 – 19:30")
                        .timeOfDay("Chiều")
                        .skillLevel("TB+")
                        .feePerSession(70000)
                        .perks("Ưu đãi riêng thành viên · Giải đấu nội bộ")
                        .slogan("Chơi đẹp - Sống khỏe - Vui hết nấc - Giao lưu hết mình")
                        .badgeText("CLB mới")
                        .baseMembers(14)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông T&T Hòa Phước")
                        .sport("Cầu lông")
                        .venueName("T&T Badminton")
                        .address("534 Phạm Hùng, Hòa Phước, Hòa Vang, Đà Nẵng")
                        .city("Đà Nẵng")
                        .latitude(15.9835)
                        .longitude(108.2136)
                        .scheduleText("T3, T5, T7 | 18:00 – 21:00")
                        .timeOfDay("Tối")
                        .skillLevel("Mọi trình độ")
                        .feePerSession(60000)
                        .perks("Ưu đãi riêng thành viên · Có Host dẫn dắt")
                        .slogan("Kết nối đam mê cầu lông Hòa Vang - Hòa Xuân")
                        .badgeText("CLB tích cực")
                        .baseMembers(22)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông Tiên Sơn Morning")
                        .sport("Cầu lông")
                        .venueName("Cụm sân Cầu lông Tiên Sơn")
                        .address("Phan Đăng Lưu, Hải Châu, Đà Nẵng")
                        .city("Đà Nẵng")
                        .latitude(16.0319)
                        .longitude(108.2239)
                        .scheduleText("T2 -> CN | 06:00 – 08:30")
                        .timeOfDay("Sáng")
                        .skillLevel("Trung bình")
                        .feePerSession(55000)
                        .perks("Đặc quyền riêng thành viên · Nước suối miễn phí")
                        .slogan("Năng lượng buổi sáng cùng cầu lông Tiên Sơn")
                        .badgeText("CLB tích cực")
                        .baseMembers(18)
                        .featured(false)
                        .build(),
                Club.builder()
                        .name("CLB B&L Badminton Social")
                        .sport("Cầu lông")
                        .venueName("B&L Badminton")
                        .address("116 Đỗ Đốc Lân, Hòa Xuân, Cẩm Lệ, Đà Nẵng")
                        .city("Đà Nẵng")
                        .latitude(16.0046)
                        .longitude(108.2156)
                        .scheduleText("T2, T4, CN | 19:00 – 21:30")
                        .timeOfDay("Tối")
                        .skillLevel("Khá - Giỏi")
                        .feePerSession(85000)
                        .perks("Ưu đãi riêng thành viên · Cầu thi đấu Yonex")
                        .slogan("Đánh đôi kèo căng · Nâng trình mỗi tuần")
                        .badgeText("CLB tích cực")
                        .baseMembers(16)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("Happy Pickleball - Co.opmart Đà Nẵng")
                        .sport("Pickleball")
                        .venueName("Happy Pickleball Đà Nẵng")
                        .address("478 Điện Biên Phủ, Thanh Khê, Đà Nẵng")
                        .city("Đà Nẵng")
                        .latitude(16.0660)
                        .longitude(108.1875)
                        .scheduleText("T2 -> CN | 07:00 – 12:00")
                        .timeOfDay("Sáng")
                        .skillLevel("Mọi trình độ")
                        .feePerSession(40000)
                        .perks("Đặc quyền riêng dành cho thành viên")
                        .slogan("CLB Pickleball thân thiện cho người mới")
                        .badgeText("CLB mới")
                        .baseMembers(12)
                        .featured(false)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông Phú Thọ Giao Lưu")
                        .sport("Cầu lông")
                        .venueName("Cụm sân Cầu lông Phú Thọ")
                        .address("219 Lý Thường Kiệt, Quận 11, TP.HCM")
                        .city("TP.HCM")
                        .latitude(10.7688)
                        .longitude(106.6573)
                        .scheduleText("T3, T5, T7 | 18:00 – 21:00")
                        .timeOfDay("Tối")
                        .skillLevel("Mọi trình độ")
                        .feePerSession(80000)
                        .perks("Ưu đãi riêng thành viên · Có Host xếp kèo")
                        .slogan("Hội tụ anh em yêu cầu lông Quận 11 & Quận 10")
                        .badgeText("CLB tích cực")
                        .baseMembers(35)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông Nguyễn Du Pro")
                        .sport("Cầu lông")
                        .venueName("Cụm sân Cầu lông Nguyễn Du")
                        .address("116 Nguyễn Du, Quận 1, TP.HCM")
                        .city("TP.HCM")
                        .latitude(10.7745)
                        .longitude(106.6930)
                        .scheduleText("T2, T4, T6 | 19:00 – 22:00")
                        .timeOfDay("Tối")
                        .skillLevel("Khá - Giỏi")
                        .feePerSession(110000)
                        .perks("Ưu đãi riêng thành viên · Chia sân theo trình độ")
                        .slogan("Sân thảm tiêu chuẩn · Giao lưu đẳng cấp Quận 1")
                        .badgeText("CLB tích cực")
                        .baseMembers(28)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông Kỳ Hòa Chiều")
                        .sport("Cầu lông")
                        .venueName("Sân cầu lông Kỳ Hòa")
                        .address("238 Đường 3/2, Quận 10, TP.HCM")
                        .city("TP.HCM")
                        .latitude(10.7740)
                        .longitude(106.6675)
                        .scheduleText("T2 -> T6 | 15:00 – 18:00")
                        .timeOfDay("Chiều")
                        .skillLevel("Trung bình")
                        .feePerSession(70000)
                        .perks("Ưu đãi riêng thành viên · Tặng nước suối")
                        .slogan("Đánh cầu buổi chiều giải tỏa căng thẳng")
                        .badgeText("CLB mới")
                        .baseMembers(15)
                        .featured(false)
                        .build(),
                Club.builder()
                        .name("CLB Nestworld Pickleball Social Thủ Đức")
                        .sport("Pickleball")
                        .venueName("NESTWORLD BADMINTON - PICKLEBALL")
                        .address("Thảo Điền, TP. Thủ Đức, TP.HCM")
                        .city("TP.HCM")
                        .latitude(10.8045)
                        .longitude(106.7362)
                        .scheduleText("T3, T5, T7 | 18:00 – 21:00")
                        .timeOfDay("Tối")
                        .skillLevel("TB+")
                        .feePerSession(50000)
                        .perks("Ưu đãi riêng thành viên · Có Host dẫn dắt")
                        .slogan("Social hàng tuần · Kết nối cộng đồng Pickleball")
                        .badgeText("CLB tích cực")
                        .baseMembers(19)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông Cầu Giấy Active")
                        .sport("Cầu lông")
                        .venueName("Cụm sân Cầu lông Cầu Giấy")
                        .address("35 Trần Quý Kiên, Cầu Giấy, Hà Nội")
                        .city("Hà Nội")
                        .latitude(21.0338)
                        .longitude(105.7941)
                        .scheduleText("T2, T4, T6 | 18:00 – 21:00")
                        .timeOfDay("Tối")
                        .skillLevel("Mọi trình độ")
                        .feePerSession(90000)
                        .perks("Ưu đãi riêng thành viên · Giải nội bộ hàng tháng")
                        .slogan("Chào đón thành viên mới khu vực Cầu Giấy")
                        .badgeText("CLB tích cực")
                        .baseMembers(31)
                        .featured(true)
                        .build(),
                Club.builder()
                        .name("CLB Cầu lông Bách Khoa Giao Hữu")
                        .sport("Cầu lông")
                        .venueName("Sân cầu lông Bách Khoa")
                        .address("42 Tạ Quang Bửu, Hai Bà Trưng, Hà Nội")
                        .city("Hà Nội")
                        .latitude(21.0046)
                        .longitude(105.8473)
                        .scheduleText("T3, T5, CN | 17:30 – 20:00")
                        .timeOfDay("Chiều")
                        .skillLevel("Cơ bản")
                        .feePerSession(65000)
                        .perks("Ưu đãi sinh viên & thành viên mới")
                        .slogan("Tập luyện cơ bản & ghép cặp đánh đôi vui vẻ")
                        .badgeText("CLB mới")
                        .baseMembers(24)
                        .featured(false)
                        .build(),
                Club.builder()
                        .name("CLB Quần Ngựa Badminton Club")
                        .sport("Cầu lông")
                        .venueName("Cung Thể thao Quần Ngựa")
                        .address("30 Văn Cao, Ba Đình, Hà Nội")
                        .city("Hà Nội")
                        .latitude(21.0389)
                        .longitude(105.8154)
                        .scheduleText("T7, CN | 07:30 – 11:00")
                        .timeOfDay("Sáng")
                        .skillLevel("Khá - Giỏi")
                        .feePerSession(120000)
                        .perks("Sân thi đấu lớn · Huấn luyện viên hướng dẫn")
                        .slogan("Giao lưu cuối tuần tại Cung Thể thao Quần Ngựa")
                        .badgeText("CLB tích cực")
                        .baseMembers(26)
                        .featured(true)
                        .build()
        ));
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
