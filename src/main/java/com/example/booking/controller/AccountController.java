package com.example.booking.controller;

import com.example.booking.dto.UserDto;
import com.example.booking.entity.Booking;
import com.example.booking.entity.ClubMembership;
import com.example.booking.entity.CourtPass;
import com.example.booking.entity.ExploreItem;
import com.example.booking.entity.ExploreRegistration;
import com.example.booking.entity.User;
import com.example.booking.entity.UserFeedback;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.ClubMembershipRepository;
import com.example.booking.repository.CourtPassRepository;
import com.example.booking.repository.ExploreItemRepository;
import com.example.booking.repository.ExploreRegistrationRepository;
import com.example.booking.repository.UserFeedbackRepository;
import com.example.booking.repository.UserRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.security.UserAccountService;
import com.example.booking.service.BookingEventBroker;
import com.example.booking.service.BookingTimePolicy;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/account")
@RequiredArgsConstructor
@Tag(name = "Account")
public class AccountController {

    private final UserRepository userRepo;
    private final UserAccountService userAccountService;
    private final BookingRepository bookingRepo;
    private final ClubMembershipRepository clubMembershipRepo;
    private final ExploreRegistrationRepository exploreRegRepo;
    private final ExploreItemRepository exploreItemRepo;
    private final CourtPassRepository courtPassRepo;
    private final UserFeedbackRepository userFeedbackRepo;
    private final BookingEventBroker eventBroker;

    private final SecurityContextRepository securityContextRepository = new HttpSessionSecurityContextRepository();

    public record ProfileUpdateRequest(String name) {}
    public record ChangePasswordRequest(String currentPassword, String newPassword) {}
    public record FeedbackRequest(String kind, String venueName, String subject, String content) {}

    @GetMapping("/overview")
    public Map<String, Object> overview(@AuthenticationPrincipal AppUserPrincipal principal) {
        Long userId = principal.getUserId();
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
        UserDto userDto = UserDto.from(user);

        List<Booking> bookings = bookingRepo.findByUserIdOrderByBookingDateDescStartHourDesc(userId);
        long activeBookingsCount = bookings.stream()
                .filter(b -> BookingTimePolicy.ACTIVE_STATUSES.contains(b.getStatus()))
                .count();
        long confirmedBookingsCount = bookings.stream()
                .filter(b -> "CONFIRMED".equals(b.getStatus()))
                .count();
        long totalBookingsCount = bookings.size();

        List<ClubMembership> clubs = clubMembershipRepo.findByUserIdOrderByCreatedAtDesc(userId);
        long joinedClubsCount = clubs.stream().filter(m -> "APPROVED".equals(m.getStatus())).count();
        long pendingClubsCount = clubs.stream().filter(m -> "PENDING".equals(m.getStatus())).count();
        long totalClubsCount = clubs.size();

        List<ExploreRegistration> regs = exploreRegRepo.findByUserId(userId);
        Map<Long, ExploreItem> itemMap = exploreItemRepo.findAll().stream()
                .collect(Collectors.toMap(ExploreItem::getId, Function.identity()));

        long coursesCount = 0;
        long membershipsCount = 0;
        long promosCount = 0;
        long socialCount = 0;
        long eventsCount = 0;
        for (ExploreRegistration reg : regs) {
            ExploreItem it = itemMap.get(reg.getItemId());
            if (it == null || it.getCategory() == null) {
                continue;
            }
            switch (it.getCategory().toUpperCase()) {
                case "COURSE" -> coursesCount++;
                case "MEMBERSHIP" -> membershipsCount++;
                case "DEAL", "PROMO" -> promosCount++;
                case "SOCIAL" -> socialCount++;
                case "EVENT" -> eventsCount++;
                default -> { }
            }
        }

        List<CourtPass> myPasses = courtPassRepo.findBySellerUserIdOrBuyerUserIdOrderByCreatedAtDesc(userId, userId);
        long openPassesCount = myPasses.stream()
                .filter(p -> "OPEN".equals(p.getStatus()) && userId.equals(p.getSellerUserId()))
                .count();
        long feedbacksCount = userFeedbackRepo.findByUserIdOrderByCreatedAtDesc(userId).size();

        long points = confirmedBookingsCount * 100L + joinedClubsCount * 50L + (coursesCount + membershipsCount) * 80L;
        String tierName;
        String nextTierName;
        Integer nextTierPoints;
        if (points >= 1500) {
            tierName = "Thành viên Kim Cương";
            nextTierName = null;
            nextTierPoints = null;
        } else if (points >= 700) {
            tierName = "Thành viên Vàng";
            nextTierName = "Thành viên Kim Cương";
            nextTierPoints = 1500;
        } else if (points >= 250) {
            tierName = "Thành viên Bạc";
            nextTierName = "Thành viên Vàng";
            nextTierPoints = 700;
        } else {
            tierName = "Thành viên Mới";
            nextTierName = "Thành viên Bạc";
            nextTierPoints = 250;
        }

        Map<String, Object> tier = new LinkedHashMap<>();
        tier.put("name", tierName);
        tier.put("points", points);
        tier.put("nextTierName", nextTierName);
        tier.put("nextTierPoints", nextTierPoints);

        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("activeBookingsCount", activeBookingsCount);
        counts.put("confirmedBookingsCount", confirmedBookingsCount);
        counts.put("totalBookingsCount", totalBookingsCount);
        counts.put("joinedClubsCount", joinedClubsCount);
        counts.put("pendingClubsCount", pendingClubsCount);
        counts.put("totalClubsCount", totalClubsCount);
        counts.put("coursesCount", coursesCount);
        counts.put("membershipsCount", membershipsCount);
        counts.put("promosCount", promosCount);
        counts.put("socialCount", socialCount);
        counts.put("eventsCount", eventsCount);
        counts.put("openPassesCount", openPassesCount);
        counts.put("totalPassesCount", myPasses.size());
        counts.put("feedbacksCount", feedbacksCount);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("user", userDto);
        res.put("hasPassword", user.getPasswordHash() != null && !user.getPasswordHash().isBlank());
        res.put("tier", tier);
        res.put("counts", counts);
        return res;
    }

    @PutMapping("/profile")
    public UserDto updateProfile(
            @RequestBody ProfileUpdateRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal,
            HttpServletRequest request,
            HttpServletResponse response) {
        User updated = userAccountService.updateDisplayName(principal.getUserId(), req != null ? req.name() : null);
        AppUserPrincipal refreshed = new AppUserPrincipal(updated);
        Authentication auth = new UsernamePasswordAuthenticationToken(
                refreshed, null, refreshed.getAuthorities());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return UserDto.from(updated);
    }

    @PostMapping("/change-password")
    public Map<String, Object> changePassword(
            @RequestBody ChangePasswordRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        userAccountService.changePassword(
                principal.getUserId(),
                req != null ? req.currentPassword() : null,
                req != null ? req.newPassword() : null);
        return Map.of("ok", true, "message", "Đổi mật khẩu thành công");
    }

    @GetMapping("/registrations")
    public List<Map<String, Object>> myRegistrations(
            @RequestParam(required = false) String category,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        List<ExploreRegistration> regs = exploreRegRepo.findByUserId(principal.getUserId()).stream()
                .sorted(Comparator.comparing(ExploreRegistration::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
        Map<Long, ExploreItem> itemMap = exploreItemRepo.findAll().stream()
                .collect(Collectors.toMap(ExploreItem::getId, Function.identity()));

        return regs.stream()
                .map(r -> {
                    ExploreItem it = itemMap.get(r.getItemId());
                    if (it == null) {
                        return null;
                    }
                    if (category != null && !category.isBlank()) {
                        String reqCat = category.trim().toUpperCase();
                        String itemCat = it.getCategory() != null ? it.getCategory().trim().toUpperCase() : "";
                        boolean match = reqCat.equals(itemCat)
                                || ("PROMO".equals(reqCat) && "DEAL".equals(itemCat))
                                || ("DEAL".equals(reqCat) && "PROMO".equals(itemCat));
                        if (!match) {
                            return null;
                        }
                    }
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("registrationId", r.getId());
                    m.put("itemId", it.getId());
                    m.put("category", it.getCategory());
                    m.put("title", it.getTitle());
                    m.put("subtitle", it.getSubtitle());
                    m.put("venueName", it.getVenueName());
                    m.put("address", it.getAddress());
                    m.put("city", it.getCity());
                    m.put("sport", it.getSport());
                    m.put("tagLabel", it.getTagLabel());
                    m.put("skillLevel", it.getSkillLevel());
                    m.put("courtInfo", it.getCourtInfo());
                    m.put("eventDate", it.getEventDate());
                    m.put("startTime", it.getStartTime());
                    m.put("endTime", it.getEndTime());
                    m.put("price", it.getPrice());
                    m.put("originalPrice", it.getOriginalPrice());
                    m.put("priceUnit", it.getPriceUnit());
                    m.put("perks", it.getPerks());
                    m.put("coachOrHost", it.getCoachOrHost());
                    m.put("phone", r.getPhone() != null ? r.getPhone() : it.getPhone());
                    m.put("durationText", it.getDurationText());
                    m.put("salePeriod", it.getSalePeriod());
                    m.put("note", r.getNote());
                    m.put("registeredAt", r.getCreatedAt());
                    return m;
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    @GetMapping("/feedbacks")
    public List<UserFeedback> listMyFeedbacks(
            @RequestParam(required = false) String kind,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (kind != null && !kind.isBlank()) {
            return userFeedbackRepo.findByUserIdAndKindOrderByCreatedAtDesc(
                    principal.getUserId(), kind.trim().toUpperCase());
        }
        return userFeedbackRepo.findByUserIdOrderByCreatedAtDesc(principal.getUserId());
    }

    @PostMapping("/feedbacks")
    @Transactional
    public ResponseEntity<UserFeedback> submitFeedback(
            @RequestBody FeedbackRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (req == null || req.subject() == null || req.subject().isBlank()
                || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ tiêu đề và nội dung");
        }
        String normalizedKind = "COMPLAINT".equalsIgnoreCase(req.kind()) ? "COMPLAINT" : "FEEDBACK";
        String cleanSubject = req.subject().trim();
        if (cleanSubject.length() > 180) {
            cleanSubject = cleanSubject.substring(0, 180);
        }
        String cleanContent = req.content().trim();
        if (cleanContent.length() > 1000) {
            cleanContent = cleanContent.substring(0, 1000);
        }
        String cleanVenue = req.venueName() != null && !req.venueName().isBlank() ? req.venueName().trim() : null;

        UserFeedback saved = userFeedbackRepo.save(UserFeedback.builder()
                .userId(principal.getUserId())
                .userName(principal.getDisplayName())
                .userEmail(principal.getEmail())
                .kind(normalizedKind)
                .venueName(cleanVenue)
                .subject(cleanSubject)
                .content(cleanContent)
                .status("OPEN")
                .build());
        eventBroker.publish("FEEDBACK_UPDATED", "Có " + ("COMPLAINT".equals(normalizedKind) ? "khiếu nại" : "góp ý") + " mới từ người dùng");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }
}
