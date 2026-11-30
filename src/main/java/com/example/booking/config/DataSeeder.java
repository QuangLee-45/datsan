package com.example.booking.config;

import com.example.booking.entity.Club;
import com.example.booking.entity.Court;
import com.example.booking.entity.ExploreItem;
import com.example.booking.entity.User;
import com.example.booking.entity.Venue;
import com.example.booking.repository.ClubRepository;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.ExploreItemRepository;
import com.example.booking.repository.UserRepository;
import com.example.booking.repository.VenueRepository;
import com.example.booking.service.BookingTimePolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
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
    private final ExploreItemRepository exploreItemRepo;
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
        ensureExploreItems(venues);
        log.info("DataSeeder completed ({} venues, {} clubs, {} explore items)",
                venues.size(), clubRepo.count(), exploreItemRepo.count());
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

    private void ensureExploreItems(List<Venue> venues) {
        if (exploreItemRepo.count() > 0) {
            return;
        }
        LocalDate today = LocalDate.now(BookingTimePolicy.VN_ZONE);
        LocalDate tomorrow = today.plusDays(1);
        Venue phuTho = venues.get(0);
        Venue tienSon = venues.size() > 1 ? venues.get(1) : phuTho;
        Venue cauGiay = venues.size() > 2 ? venues.get(2) : phuTho;

        exploreItemRepo.saveAll(List.of(
                // 6 SOCIAL
                ExploreItem.builder()
                        .category("SOCIAL").title("SOCIAL CẦU LÔNG TỐI HÒA PHƯỚC")
                        .venueName("T&T Badminton").address("534 Phạm Hùng, Hòa Vang, Đà Nẵng").city("Đà Nẵng")
                        .latitude(15.9835).longitude(108.2136).sport("Cầu lông")
                        .tagLabel("Social").skillLevel("Mọi trình độ").courtInfo("Sân 1 - 2")
                        .eventDate(today).startTime("18:00").endTime("21:00").timeOfDay("Tối")
                        .price(60000).priceUnit("vé").maxSpots(16).baseBooked(6)
                        .perks("Đã bao gồm cầu & nước suối").coachOrHost("Host Minh Quân").build(),
                ExploreItem.builder()
                        .category("SOCIAL").title("XÉ VÉ CHIỀU HÒA XUÂN")
                        .venueName("Sân cầu lông Eleven").address("184 Phan Triêm, Cẩm Lệ, Đà Nẵng").city("Đà Nẵng")
                        .latitude(16.0031).longitude(108.2225).sport("Cầu lông")
                        .tagLabel("Xé vé").skillLevel("TB+").courtInfo("Sân 1 - 2 - 3")
                        .eventDate(today).startTime("17:00").endTime("20:00").timeOfDay("Chiều")
                        .price(70000).priceUnit("vé").maxSpots(24).baseBooked(9)
                        .perks("Có Host chia cặp đều trình").coachOrHost("Host Thanh Hải").build(),
                ExploreItem.builder()
                        .category("SOCIAL").title("Social Pickleball 2.0 - 3.0")
                        .venueName("An Bình Pickleball Đà Nẵng").address("Hải Châu, Đà Nẵng").city("Đà Nẵng")
                        .latitude(16.0462).longitude(108.2116).sport("Pickleball")
                        .tagLabel("Social").skillLevel("2.0 -> 3.0").courtInfo("Sân 1")
                        .eventDate(today).startTime("16:00").endTime("20:00").timeOfDay("Chiều")
                        .price(55000).priceUnit("vé").maxSpots(12).baseBooked(4)
                        .perks("Cho mượn vợt cho người mới").coachOrHost("Host Bảo Châu").build(),
                ExploreItem.builder()
                        .category("SOCIAL").title("XÉ VÉ CẦU LÔNG PHÚ THỌ")
                        .venueId(phuTho.getId()).venueName(phuTho.getName()).address(phuTho.getAddress()).city("TP.HCM")
                        .latitude(phuTho.getLatitude()).longitude(phuTho.getLongitude()).sport("Cầu lông")
                        .tagLabel("Xé vé").skillLevel("Trung bình").courtInfo("Sân 1 - 2")
                        .eventDate(today).startTime("19:00").endTime("22:00").timeOfDay("Tối")
                        .price(80000).priceUnit("vé").maxSpots(16).baseBooked(10)
                        .perks("Cầu thi đấu Yonex AS50").coachOrHost("Host Thành Đạt").build(),
                ExploreItem.builder()
                        .category("SOCIAL").title("Social Cầu Lông Sáng Cầu Giấy")
                        .venueId(cauGiay.getId()).venueName(cauGiay.getName()).address(cauGiay.getAddress()).city("Hà Nội")
                        .latitude(cauGiay.getLatitude()).longitude(cauGiay.getLongitude()).sport("Cầu lông")
                        .tagLabel("Social").skillLevel("1.5 -> 3.5").courtInfo("Sân 2 - 3")
                        .eventDate(tomorrow).startTime("07:00").endTime("10:00").timeOfDay("Sáng")
                        .price(75000).priceUnit("vé").maxSpots(16).baseBooked(5)
                        .perks("Miễn phí gửi xe & trà đá").coachOrHost("Host Tuấn Anh").build(),
                ExploreItem.builder()
                        .category("SOCIAL").title("Social Giao Lưu Tiên Sơn")
                        .venueId(tienSon.getId()).venueName(tienSon.getName()).address(tienSon.getAddress()).city("Đà Nẵng")
                        .latitude(tienSon.getLatitude()).longitude(tienSon.getLongitude()).sport("Cầu lông")
                        .tagLabel("Social").skillLevel("Mọi trình độ").courtInfo("Sân 1 - 3")
                        .eventDate(tomorrow).startTime("18:30").endTime("21:30").timeOfDay("Tối")
                        .price(65000).priceUnit("vé").maxSpots(18).baseBooked(7)
                        .perks("Đánh xoay vòng liên tục không chờ lâu").coachOrHost("Host Hoàng Nam").build(),

                // 3 EVENT
                ExploreItem.builder()
                        .category("EVENT").title("Xé vé 18h00-22h00 · #sukiensocial")
                        .subtitle("Sự kiện giao lưu đánh đôi cuối tuần")
                        .venueId(tienSon.getId()).venueName(tienSon.getName()).address(tienSon.getAddress()).city("Đà Nẵng")
                        .latitude(tienSon.getLatitude()).longitude(tienSon.getLongitude()).sport("Cầu lông")
                        .tagLabel("Xé vé").skillLevel("Mọi trình độ").courtInfo("Sân 1 - 2 - 3")
                        .eventDate(today).startTime("18:00").endTime("22:00").timeOfDay("Tối")
                        .price(60000).priceUnit("vé").maxSpots(16).baseBooked(10)
                        .perks("Mỗi vé free 1 nước suối").coachOrHost("Anh Linh và 9 người khác").build(),
                ExploreItem.builder()
                        .category("EVENT").title("Social sáng · Giao hữu Cầu lông")
                        .subtitle("Sự kiện mới #sukiensocial")
                        .venueId(phuTho.getId()).venueName(phuTho.getName()).address(phuTho.getAddress()).city("TP.HCM")
                        .latitude(phuTho.getLatitude()).longitude(phuTho.getLongitude()).sport("Cầu lông")
                        .tagLabel("Social").skillLevel("2.0 -> 3.0").courtInfo("Sân 3 - 4")
                        .eventDate(tomorrow).startTime("08:00").endTime("12:00").timeOfDay("Sáng")
                        .price(75000).priceUnit("vé").maxSpots(24).baseBooked(8)
                        .perks("Chia bảng đánh vòng tròn vui vẻ").coachOrHost("CLB Phú Thọ").build(),
                ExploreItem.builder()
                        .category("EVENT").title("Drill & Social Newbie")
                        .subtitle("Luyện tập kỹ thuật cơ bản & ghép trận")
                        .venueId(cauGiay.getId()).venueName(cauGiay.getName()).address(cauGiay.getAddress()).city("Hà Nội")
                        .latitude(cauGiay.getLatitude()).longitude(cauGiay.getLongitude()).sport("Pickleball")
                        .tagLabel("Social").skillLevel("1.0 -> 2.5").courtInfo("Pickleball 1 - 2")
                        .eventDate(tomorrow).startTime("13:00").endTime("17:00").timeOfDay("Chiều")
                        .price(50000).priceUnit("vé").maxSpots(16).baseBooked(10)
                        .perks("Có HLV hướng dẫn 30 phút đầu").coachOrHost("Loan và 9 người khác").build(),

                // 3 MEMBERSHIP
                ExploreItem.builder()
                        .category("MEMBERSHIP").title("Morning Class 500K (6h-12h)")
                        .subtitle("Ưu đãi gói hội viên mới #uudaigoihovien")
                        .venueId(tienSon.getId()).venueName(tienSon.getName()).address(tienSon.getAddress()).city("Đà Nẵng")
                        .latitude(tienSon.getLatitude()).longitude(tienSon.getLongitude()).sport("Cầu lông")
                        .tagLabel("Thẻ hội viên").durationText("1 Tháng").salePeriod("Không giới hạn")
                        .price(500000).priceUnit("gói").maxSpots(100).baseBooked(12)
                        .perks("Giảm 20% tiền sân khung giờ sáng").build(),
                ExploreItem.builder()
                        .category("MEMBERSHIP").title("Membership 3 tháng liên tiếp")
                        .subtitle("Trở thành hội viên thân thiết với giá ưu đãi")
                        .venueId(phuTho.getId()).venueName(phuTho.getName()).address(phuTho.getAddress()).city("TP.HCM")
                        .latitude(phuTho.getLatitude()).longitude(phuTho.getLongitude()).sport("Cầu lông")
                        .tagLabel("Thẻ hội viên").durationText("3 Tháng").salePeriod("Không giới hạn")
                        .price(1500000).priceUnit("gói").maxSpots(80).baseBooked(18)
                        .perks("Tặng 2 giờ đặt sân miễn phí & giữ tủ đồ").build(),
                ExploreItem.builder()
                        .category("MEMBERSHIP").title("Thẻ Social Sáng & Trưa")
                        .subtitle("Ưu đãi gói hội viên mới #uudaigoihovien")
                        .venueId(cauGiay.getId()).venueName(cauGiay.getName()).address(cauGiay.getAddress()).city("Hà Nội")
                        .latitude(cauGiay.getLatitude()).longitude(cauGiay.getLongitude()).sport("Pickleball")
                        .tagLabel("Thẻ Social").durationText("1 Tháng").salePeriod("06:00 - 14:00")
                        .price(750000).priceUnit("gói").maxSpots(50).baseBooked(9)
                        .perks("Vào tất cả buổi Social sáng miễn phí").build(),

                // 3 COURSE
                ExploreItem.builder()
                        .category("COURSE").title("Lớp học Cầu lông Cơ bản – Nâng cao")
                        .subtitle("Tham gia khóa học cùng huấn luyện viên #academy")
                        .venueId(tienSon.getId()).venueName(tienSon.getName()).address(tienSon.getAddress()).city("Đà Nẵng")
                        .latitude(tienSon.getLatitude()).longitude(tienSon.getLongitude()).sport("Cầu lông")
                        .tagLabel("Khóa học").eventDate(today).startTime("19:30").endTime("21:00")
                        .durationText("T2, T4, T6").price(900000).priceUnit("Tháng").maxSpots(12).baseBooked(6)
                        .coachOrHost("HLV Minh Tiến (cấp Quốc gia)").phone("0905 123 456").build(),
                ExploreItem.builder()
                        .category("COURSE").title("Lớp học Cầu lông Kèm 1:1")
                        .subtitle("Huấn luyện viên chuyên nghiệp tại sân")
                        .venueId(phuTho.getId()).venueName(phuTho.getName()).address(phuTho.getAddress()).city("TP.HCM")
                        .latitude(phuTho.getLatitude()).longitude(phuTho.getLongitude()).sport("Cầu lông")
                        .tagLabel("Khóa học").eventDate(today).startTime("17:30").endTime("19:00")
                        .durationText("T2, T3, T4, T5, T6, T7").price(300000).priceUnit("Buổi").maxSpots(6).baseBooked(2)
                        .coachOrHost("Thầy Thái - Phú Thọ Badminton").phone("0909 764 665").build(),
                ExploreItem.builder()
                        .category("COURSE").title("Lớp học Pickleball Newbie")
                        .subtitle("Chỉnh kỹ thuật di chuyển & dinking bài bản")
                        .venueName("T-SMASH Club").address("Hải Châu, Đà Nẵng").city("Đà Nẵng")
                        .latitude(16.0715).longitude(108.2185).sport("Pickleball")
                        .tagLabel("Khóa học").eventDate(today).startTime("09:00").endTime("10:30")
                        .durationText("T2 -> T6").price(350000).priceUnit("Buổi").maxSpots(10).baseBooked(4)
                        .coachOrHost("HLV Tuấn Anh").phone("0912 553 615").build(),

                // 3 DEAL
                ExploreItem.builder()
                        .category("DEAL").title("Ưu đãi sân trống khung giờ vàng")
                        .subtitle("Ưu đãi sân trống trong hôm nay #uudaisantrong")
                        .venueId(tienSon.getId()).venueName(tienSon.getName()).address(tienSon.getAddress()).city("Đà Nẵng")
                        .latitude(tienSon.getLatitude()).longitude(tienSon.getLongitude()).sport("Cầu lông")
                        .tagLabel("Ưu đãi").courtInfo("Sân 1 · 19:00 - 21:00").eventDate(today)
                        .startTime("19:00").endTime("21:00").price(65000).originalPrice(80000).priceUnit("giờ")
                        .maxSpots(4).baseBooked(0).build(),
                ExploreItem.builder()
                        .category("DEAL").title("Giảm giá đặc biệt buổi trưa & tối")
                        .subtitle("Ưu đãi sân trống trong hôm nay #uudaisantrong")
                        .venueId(phuTho.getId()).venueName(phuTho.getName()).address(phuTho.getAddress()).city("TP.HCM")
                        .latitude(phuTho.getLatitude()).longitude(phuTho.getLongitude()).sport("Cầu lông")
                        .tagLabel("Ưu đãi").courtInfo("Sân 2 · 20:00 - 22:00").eventDate(today)
                        .startTime("20:00").endTime("22:00").price(70000).originalPrice(90000).priceUnit("giờ")
                        .maxSpots(4).baseBooked(0).build(),
                ExploreItem.builder()
                        .category("DEAL").title("Flash Sale sân Cầu Giấy hôm nay")
                        .subtitle("Ưu đãi sân trống trong hôm nay #uudaisantrong")
                        .venueId(cauGiay.getId()).venueName(cauGiay.getName()).address(cauGiay.getAddress()).city("Hà Nội")
                        .latitude(cauGiay.getLatitude()).longitude(cauGiay.getLongitude()).sport("Cầu lông")
                        .tagLabel("Ưu đãi").courtInfo("Sân 1 · 18:00 - 20:00").eventDate(today)
                        .startTime("18:00").endTime("20:00").price(80000).originalPrice(100000).priceUnit("giờ")
                        .maxSpots(4).baseBooked(0).build()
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
