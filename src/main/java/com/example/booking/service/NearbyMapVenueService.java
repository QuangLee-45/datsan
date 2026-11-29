package com.example.booking.service;

import com.example.booking.dto.NearbyMapVenueDto;
import com.example.booking.dto.PartnerSyncRequest;
import com.example.booking.dto.VenueSummaryDto;
import com.example.booking.entity.Court;
import com.example.booking.entity.Venue;
import com.example.booking.repository.CourtRepository;
import com.example.booking.repository.VenueRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Discovers real nearby badminton courts around the user's coordinates by combining:
 * 1) Already-registered venues in PostgreSQL,
 * 2) Curated real Vietnam Google Maps partner catalog, and
 * 3) Live OpenStreetMap/Photon spatial lookup (cached, fast timeout fallback).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class NearbyMapVenueService {

    private final VenueService venueService;
    private final VenueRepository venueRepo;
    private final CourtRepository courtRepo;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .build();

    private record PartnerSeed(String name, String address, String openHours, double lat, double lng, int minPrice, int maxPrice) {}
    private record CachedOsm(long fetchedAtMs, List<PartnerSeed> items) {}

    private final Map<String, CachedOsm> osmCache = new ConcurrentHashMap<>();
    private static final long CACHE_TTL_MS = 10 * 60 * 1000L;

    private static final List<PartnerSeed> VIETNAM_GOOGLE_MAPS_PARTNERS = List.of(
            // Đà Nẵng
            new PartnerSeed("Sân cầu lông Quân Khu 5", "7 Duy Tân, Hải Châu, Đà Nẵng", "05:30 - 22:30", 16.0462, 108.2116, 70000, 90000),
            new PartnerSeed("Sân cầu lông Hunter", "24 Lê Tấn Trung, Sơn Trà, Đà Nẵng", "05:30 - 23:00", 16.0856, 108.2348, 70000, 95000),
            new PartnerSeed("Cụm sân Cầu lông Tiên Sơn", "Phan Đăng Lưu, Hải Châu, Đà Nẵng", "06:00 - 22:00", 16.0319, 108.2239, 80000, 100000),
            new PartnerSeed("B&L Badminton", "116 Đỗ Đốc Lân, Hòa Xuân, Cẩm Lệ, Đà Nẵng", "05:00 - 22:30", 16.0046, 108.2156, 75000, 95000),
            new PartnerSeed("Sân cầu lông Eleven", "184 Phan Triêm, Hòa Xuân, Cẩm Lệ, Đà Nẵng", "05:00 - 23:30", 16.0031, 108.2225, 80000, 100000),
            new PartnerSeed("T&T Badminton", "534 Phạm Hùng, Hòa Phước, Hòa Vang, Đà Nẵng", "05:00 - 24:00", 15.9835, 108.2136, 70000, 90000),
            new PartnerSeed("Gold Sport Badminton", "Quốc lộ 1A, Cồn Mong, Hòa Xuân, Đà Nẵng", "05:00 - 22:00", 15.9935, 108.2030, 75000, 95000),
            new PartnerSeed("Sân cầu lông Liên Chiểu", "42 Ngô Thì Nhậm, Liên Chiểu, Đà Nẵng", "05:30 - 22:30", 16.0692, 108.1518, 65000, 85000),
            new PartnerSeed("Sân cầu lông Hải Châu", "78 Lê Duẩn, Hải Châu, Đà Nẵng", "06:00 - 22:00", 16.0715, 108.2185, 80000, 100000),

            // TP. Hồ Chí Minh
            new PartnerSeed("Cụm sân Cầu lông Phú Thọ", "219 Lý Thường Kiệt, Quận 11, TP.HCM", "06:00 - 22:00", 10.7688, 106.6573, 80000, 100000),
            new PartnerSeed("Cụm sân Cầu lông Nguyễn Du", "116 Nguyễn Du, Quận 1, TP.HCM", "06:00 - 22:00", 10.7745, 106.6930, 100000, 120000),
            new PartnerSeed("Sân cầu lông Kỳ Hòa", "238 Đường 3/2, Quận 10, TP.HCM", "05:30 - 23:00", 10.7740, 106.6675, 90000, 120000),
            new PartnerSeed("Sân cầu lông Viettel", "158 Hoàng Hoa Thám, Tân Bình, TP.HCM", "05:30 - 22:30", 10.8020, 106.6472, 85000, 110000),
            new PartnerSeed("Sân cầu lông Tây Thạnh", "Hẻm 56 Nguyễn Hữu Tiến, Tân Phú, TP.HCM", "05:30 - 23:00", 10.8101, 106.6266, 80000, 100000),
            new PartnerSeed("Sân cầu lông The B Hương Lộ 2", "Hương Lộ 2, Bình Trị Đông, Bình Tân, TP.HCM", "06:00 - 22:30", 10.7664, 106.6001, 75000, 95000),
            new PartnerSeed("Sân cầu lông Lan Anh", "Hẻm 81 Đường số 7, Linh Xuân, Thủ Đức, TP.HCM", "05:30 - 22:30", 10.8604, 106.7694, 80000, 100000),
            new PartnerSeed("Sân cầu lông Bình Triệu", "42 Đường số 8, Hiệp Bình Chánh, Thủ Đức, TP.HCM", "06:00 - 22:30", 10.8275, 106.7160, 80000, 100000),

            // Hà Nội
            new PartnerSeed("Cụm sân Cầu lông Cầu Giấy", "35 Trần Quý Kiên, Cầu Giấy, Hà Nội", "06:00 - 22:00", 21.0338, 105.7941, 90000, 110000),
            new PartnerSeed("Cung Thể thao Quần Ngựa", "30 Văn Cao, Ba Đình, Hà Nội", "06:00 - 22:00", 21.0389, 105.8154, 90000, 120000),
            new PartnerSeed("Sân cầu lông Bách Khoa", "42 Tạ Quang Bửu, Hai Bà Trưng, Hà Nội", "06:00 - 22:30", 21.0046, 105.8473, 85000, 110000),
            new PartnerSeed("Sân cầu lông LC300", "Phố Vũ Đức Úy, Thanh Liệt, Thanh Trì, Hà Nội", "06:00 - 22:30", 20.9762, 105.8004, 80000, 100000),
            new PartnerSeed("Sân cầu lông KĐT Ao Sào", "KĐT Ao Sào, Thịnh Liệt, Hoàng Mai, Hà Nội", "06:00 - 22:00", 20.9753, 105.8528, 80000, 100000),
            new PartnerSeed("Sân cầu lông Bia Bà - La Khê", "Phố Phan Đình Giót, Hà Đông, Hà Nội", "05:30 - 22:30", 20.9694, 105.7599, 75000, 95000),

            // Các tỉnh thành khác
            new PartnerSeed("Nhà thi đấu Thừa Thiên Huế", "1 Hà Huy Tập, Xuân Phú, TP. Huế", "06:00 - 22:00", 16.4637, 107.6033, 70000, 90000),
            new PartnerSeed("Sân cầu lông Cần Thơ", "24 Lê Lợi, Cái Khế, Ninh Kiều, Cần Thơ", "06:00 - 22:00", 10.0452, 105.7874, 70000, 90000),
            new PartnerSeed("Sân cầu lông Lạch Tray", "15 Lạch Tray, Ngô Quyền, Hải Phòng", "06:00 - 22:00", 20.8511, 106.6881, 75000, 95000),
            new PartnerSeed("Sân cầu lông Nha Trang", "33 Phan Chu Trinh, Xương Huân, Nha Trang", "06:00 - 22:00", 12.2535, 109.1912, 75000, 95000),
            new PartnerSeed("Sân cầu lông Vũng Tàu", "105 Nguyễn An Ninh, TP. Vũng Tàu", "06:00 - 22:00", 10.3635, 107.0843, 80000, 100000),
            new PartnerSeed("Sân cầu lông Đồng Nai", "5 Nguyễn Ái Quốc, Tân Phong, Biên Hòa", "06:00 - 22:00", 10.9574, 106.8427, 75000, 95000),
            new PartnerSeed("Sân cầu lông Bình Dương", "234 Đại lộ Bình Dương, Thủ Dầu Một", "06:00 - 22:00", 10.9804, 106.6519, 75000, 95000)
    );

    public List<NearbyMapVenueDto> findNearby(double lat, double lng, double radiusKm, LocalDate date) {
        LocalDate targetDate = date != null ? date : LocalDate.now();
        int freePer4Courts = estimateRemainingSlots(targetDate, 4);

        List<VenueSummaryDto> registered = venueService.listVenues(targetDate);
        List<NearbyMapVenueDto> merged = new ArrayList<>();

        for (VenueSummaryDto s : registered) {
            Venue v = s.venue();
            if (v.getLatitude() == null || v.getLongitude() == null) continue;
            double dist = haversineKm(lat, lng, v.getLatitude(), v.getLongitude());
            merged.add(new NearbyMapVenueDto(
                    v.getId(),
                    v.getName(),
                    v.getAddress(),
                    v.getOpenHours(),
                    v.getLatitude(),
                    v.getLongitude(),
                    buildGoogleMapsUrl(v.getName(), v.getAddress(), v.getLatitude(), v.getLongitude(), v.getGoogleMapsUrl()),
                    round1(dist),
                    "REGISTERED",
                    s.courtCount(),
                    s.minPrice(),
                    s.maxPrice(),
                    s.freeSlots(),
                    s.totalSlots()
            ));
        }

        List<PartnerSeed> externalCandidates = new ArrayList<>(VIETNAM_GOOGLE_MAPS_PARTNERS);
        externalCandidates.addAll(fetchLiveOsmBadmintonCourts(lat, lng));

        for (PartnerSeed p : externalCandidates) {
            if (isDuplicate(merged, p.name(), p.lat(), p.lng())) continue;
            double dist = haversineKm(lat, lng, p.lat(), p.lng());
            merged.add(new NearbyMapVenueDto(
                    null,
                    p.name(),
                    p.address(),
                    p.openHours(),
                    p.lat(),
                    p.lng(),
                    buildGoogleMapsUrl(p.name(), p.address(), p.lat(), p.lng(), null),
                    round1(dist),
                    "GOOGLE_MAPS_PARTNER",
                    4,
                    p.minPrice(),
                    p.maxPrice(),
                    freePer4Courts,
                    64
            ));
        }

        merged.sort(Comparator.comparingDouble(NearbyMapVenueDto::distanceKm));

        List<NearbyMapVenueDto> withinRadius = merged.stream()
                .filter(v -> v.distanceKm() <= radiusKm)
                .limit(15)
                .toList();

        if (withinRadius.size() >= 4) {
            return withinRadius;
        }
        return merged.stream().limit(12).toList();
    }

    @Transactional
    public Venue syncPartnerVenue(PartnerSyncRequest req) {
        String targetNorm = normalizeName(req.name());
        List<Venue> existingAll = venueRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));

        for (Venue v : existingAll) {
            if (normalizeName(v.getName()).equals(targetNorm)) {
                return v;
            }
            if (req.latitude() != null && req.longitude() != null
                    && v.getLatitude() != null && v.getLongitude() != null
                    && haversineKm(req.latitude(), req.longitude(), v.getLatitude(), v.getLongitude()) < 0.15) {
                return v;
            }
        }

        String addr = (req.address() != null && !req.address().isBlank()) ? req.address().trim() : "Việt Nam";
        Venue created = venueRepo.save(Venue.builder()
                .name(req.name().trim())
                .address(addr)
                .openHours("06:00 - 22:00")
                .latitude(req.latitude())
                .longitude(req.longitude())
                .googleMapsUrl(req.googleMapsUrl())
                .build());

        int[] prices = {80000, 80000, 90000, 100000};
        for (int i = 0; i < prices.length; i++) {
            courtRepo.save(Court.builder()
                    .venueId(created.getId())
                    .name("Sân " + (i + 1))
                    .location(created.getAddress())
                    .pricePerHour(prices[i])
                    .latitude(created.getLatitude())
                    .longitude(created.getLongitude())
                    .googleMapsUrl(created.getGoogleMapsUrl())
                    .build());
        }
        return created;
    }

    private List<PartnerSeed> fetchLiveOsmBadmintonCourts(double lat, double lng) {
        String cacheKey = String.format(Locale.ROOT, "%.2f,%.2f", lat, lng);
        CachedOsm cached = osmCache.get(cacheKey);
        long now = System.currentTimeMillis();
        if (cached != null && (now - cached.fetchedAtMs()) < CACHE_TTL_MS) {
            return cached.items();
        }

        List<PartnerSeed> found = new ArrayList<>();
        try {
            double delta = 0.22;
            String bbox = String.format(Locale.ROOT, "%.4f,%.4f,%.4f,%.4f",
                    lng - delta, lat - delta, lng + delta, lat + delta);
            String url = "https://photon.komoot.io/api/?q="
                    + URLEncoder.encode("sân cầu lông", StandardCharsets.UTF_8)
                    + "&bbox=" + URLEncoder.encode(bbox, StandardCharsets.UTF_8)
                    + "&limit=15";

            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(4))
                    .header("User-Agent", "DatSanBadmintonApp/1.0 (https://datsan-0xq6.onrender.com)")
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode root = objectMapper.readTree(resp.body());
                for (JsonNode feat : root.path("features")) {
                    JsonNode props = feat.path("properties");
                    String name = props.path("name").asText("");
                    if (!isGenuineBadmintonName(name)) continue;

                    JsonNode coords = feat.path("geometry").path("coordinates");
                    if (!coords.isArray() || coords.size() < 2) continue;
                    double lon = coords.get(0).asDouble();
                    double la = coords.get(1).asDouble();

                    String address = joinParts(
                            props.path("street").asText(""),
                            props.path("district").asText(""),
                            props.path("city").asText("")
                    );
                    if (address.isBlank()) {
                        address = props.path("state").asText("Việt Nam");
                    }
                    found.add(new PartnerSeed(name.trim(), address, "06:00 - 22:00", la, lon, 80000, 100000));
                }
            }
        } catch (Exception e) {
            log.debug("Photon live lookup skipped: {}", e.getMessage());
        }

        osmCache.put(cacheKey, new CachedOsm(now, found));
        return found;
    }

    private static boolean isGenuineBadmintonName(String name) {
        if (name == null || name.isBlank()) return false;
        String lower = name.toLowerCase(Locale.ROOT);
        if (lower.contains("spa") || lower.contains("chó mèo") || lower.contains("cạo lông")) return false;
        return lower.contains("cầu lông") || lower.contains("cau long") || lower.contains("badminton");
    }

    private static String joinParts(String... parts) {
        List<String> nonEmpty = new ArrayList<>();
        for (String p : parts) {
            if (p != null && !p.isBlank() && !nonEmpty.contains(p.trim())) {
                nonEmpty.add(p.trim());
            }
        }
        return String.join(", ", nonEmpty);
    }

    private static boolean isDuplicate(List<NearbyMapVenueDto> list, String name, double lat, double lng) {
        String norm = normalizeName(name);
        for (NearbyMapVenueDto v : list) {
            if (normalizeName(v.name()).equals(norm)) return true;
            if (v.latitude() != null && v.longitude() != null
                    && haversineKm(lat, lng, v.latitude(), v.longitude()) < 0.15) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeName(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static String buildGoogleMapsUrl(String name, String address, Double lat, Double lng, String existing) {
        if (existing != null && !existing.isBlank()) return existing;
        if (lat != null && lng != null) {
            return "https://www.google.com/maps/search/?api=1&query=" + lat + "," + lng;
        }
        return "https://www.google.com/maps/search/?api=1&query="
                + URLEncoder.encode(name + " " + (address != null ? address : ""), StandardCharsets.UTF_8);
    }

    private static int estimateRemainingSlots(LocalDate targetDate, int courtCount) {
        LocalDate today = LocalDate.now();
        if (targetDate.isBefore(today)) return 0;
        if (targetDate.isAfter(today)) return courtCount * 16;
        int cur = LocalTime.now().getHour();
        int freePerCourt = 0;
        for (int h = 6; h < 22; h++) {
            if (h > cur) freePerCourt++;
        }
        return freePerCourt * courtCount;
    }

    private static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return r * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
