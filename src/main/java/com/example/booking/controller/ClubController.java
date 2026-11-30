package com.example.booking.controller;

import com.example.booking.entity.Club;
import com.example.booking.entity.ClubMembership;
import com.example.booking.repository.ClubMembershipRepository;
import com.example.booking.repository.ClubRepository;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.BookingEventBroker;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/clubs")
@RequiredArgsConstructor
@Tag(name = "Clubs")
public class ClubController {

    private final ClubRepository clubRepo;
    private final ClubMembershipRepository membershipRepo;
    private final BookingEventBroker eventBroker;

    public record JoinClubRequest(String phone, String note) {}

    @GetMapping
    public List<Map<String, Object>> listClubs(@AuthenticationPrincipal AppUserPrincipal principal) {
        List<Club> clubs = clubRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
        List<ClubMembership> allMemberships = membershipRepo.findAll();

        Map<Long, Long> approvedByClub = allMemberships.stream()
                .filter(m -> "APPROVED".equals(m.getStatus()))
                .collect(Collectors.groupingBy(ClubMembership::getClubId, Collectors.counting()));

        Map<Long, String> myStatusByClub = (principal != null && principal.getUserId() != null)
                ? allMemberships.stream()
                        .filter(m -> principal.getUserId().equals(m.getUserId()))
                        .collect(Collectors.toMap(ClubMembership::getClubId, ClubMembership::getStatus, (a, b) -> b))
                : Map.of();

        return clubs.stream().map(c -> {
            long approvedExtra = approvedByClub.getOrDefault(c.getId(), 0L);
            long memberCount = (c.getBaseMembers() != null ? c.getBaseMembers() : 0) + approvedExtra;
            Map<String, Object> m = toClubMap(c);
            m.put("memberCount", memberCount);
            m.put("myStatus", myStatusByClub.get(c.getId()));
            return m;
        }).toList();
    }

    @GetMapping("/my")
    public Map<String, Object> myClubs(@AuthenticationPrincipal AppUserPrincipal principal) {
        Map<Long, Club> clubMap = clubRepo.findAll().stream()
                .collect(Collectors.toMap(Club::getId, Function.identity()));
        List<ClubMembership> mine = membershipRepo.findByUserIdOrderByCreatedAtDesc(principal.getUserId());

        List<Map<String, Object>> joined = new ArrayList<>();
        List<Map<String, Object>> pending = new ArrayList<>();
        for (ClubMembership m : mine) {
            Club c = clubMap.get(m.getClubId());
            if (c == null) {
                continue;
            }
            Map<String, Object> row = toClubMap(c);
            long approvedExtra = membershipRepo.countByClubIdAndStatus(c.getId(), "APPROVED");
            row.put("memberCount", (c.getBaseMembers() != null ? c.getBaseMembers() : 0) + approvedExtra);
            row.put("membershipId", m.getId());
            row.put("membershipStatus", m.getStatus());
            row.put("joinedAt", m.getCreatedAt());
            row.put("note", m.getNote());
            if ("APPROVED".equals(m.getStatus())) {
                joined.add(row);
            } else if ("PENDING".equals(m.getStatus())) {
                pending.add(row);
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("joined", joined);
        result.put("pending", pending);
        result.put("joinedCount", joined.size());
        result.put("pendingCount", pending.size());
        return result;
    }

    @PostMapping("/{id}/join")
    @Transactional
    public ResponseEntity<ClubMembership> joinClub(
            @PathVariable Long id,
            @RequestBody(required = false) JoinClubRequest req,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        if (!clubRepo.existsById(id)) {
            throw new NoSuchElementException("Không tìm thấy câu lạc bộ #" + id);
        }
        boolean isAdmin = principal != null && principal.isAdmin();
        String targetStatus = isAdmin ? "APPROVED" : "PENDING";

        ClubMembership membership = membershipRepo.findByClubIdAndUserId(id, principal.getUserId())
                .orElseGet(() -> ClubMembership.builder()
                        .clubId(id)
                        .userId(principal.getUserId())
                        .userName(principal.getDisplayName())
                        .userEmail(principal.getEmail())
                        .build());

        membership.setUserName(principal.getDisplayName());
        membership.setUserEmail(principal.getEmail());
        membership.setPhone(req != null && req.phone() != null && !req.phone().isBlank() ? req.phone().trim() : null);
        membership.setNote(req != null && req.note() != null && !req.note().isBlank() ? req.note().trim() : null);
        membership.setStatus(targetStatus);

        ClubMembership saved = membershipRepo.save(membership);
        eventBroker.publish("CLUB_UPDATED", isAdmin ? "Admin vừa tham gia CLB" : "Có yêu cầu gia nhập CLB mới");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @DeleteMapping("/{id}/leave")
    @Transactional
    public ResponseEntity<Void> leaveClub(
            @PathVariable Long id,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        ClubMembership existing = membershipRepo.findByClubIdAndUserId(id, principal.getUserId())
                .orElseThrow(() -> new NoSuchElementException("Bạn chưa đăng ký tham gia câu lạc bộ này"));
        membershipRepo.delete(existing);
        eventBroker.publish("CLUB_UPDATED", "Thành viên vừa rời / huỷ yêu cầu CLB");
        return ResponseEntity.noContent().build();
    }

    private Map<String, Object> toClubMap(Club c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("name", c.getName());
        m.put("sport", c.getSport());
        m.put("venueName", c.getVenueName());
        m.put("address", c.getAddress());
        m.put("city", c.getCity());
        m.put("latitude", c.getLatitude());
        m.put("longitude", c.getLongitude());
        m.put("scheduleText", c.getScheduleText());
        m.put("timeOfDay", c.getTimeOfDay());
        m.put("skillLevel", c.getSkillLevel());
        m.put("feePerSession", c.getFeePerSession());
        m.put("perks", c.getPerks());
        m.put("slogan", c.getSlogan());
        m.put("badgeText", c.getBadgeText());
        m.put("featured", Boolean.TRUE.equals(c.getFeatured()));
        m.put("createdAt", c.getCreatedAt());
        return m;
    }
}
