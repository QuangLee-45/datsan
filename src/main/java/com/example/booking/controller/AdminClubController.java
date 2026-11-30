package com.example.booking.controller;

import com.example.booking.entity.Club;
import com.example.booking.entity.ClubMembership;
import com.example.booking.repository.ClubMembershipRepository;
import com.example.booking.repository.ClubRepository;
import com.example.booking.service.BookingEventBroker;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/clubs")
@RequiredArgsConstructor
@Tag(name = "Admin Clubs")
public class AdminClubController {

    private final ClubRepository clubRepo;
    private final ClubMembershipRepository membershipRepo;
    private final BookingEventBroker eventBroker;

    @PostMapping
    @Transactional
    public ResponseEntity<Club> createClub(@RequestBody Club club) {
        if (club.getName() == null || club.getName().isBlank()) {
            throw new IllegalArgumentException("Tên câu lạc bộ không được để trống");
        }
        club.setId(null);
        club.setName(club.getName().trim());
        Club saved = clubRepo.save(club);
        eventBroker.publish("CLUB_UPDATED", "Admin vừa tạo câu lạc bộ mới");
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> deleteClub(@PathVariable Long id) {
        if (!clubRepo.existsById(id)) {
            throw new NoSuchElementException("Không tìm thấy câu lạc bộ #" + id);
        }
        clubRepo.deleteById(id);
        eventBroker.publish("CLUB_UPDATED", "Admin vừa xoá một câu lạc bộ");
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/requests")
    public Map<String, Object> listRequests() {
        Map<Long, Club> clubMap = clubRepo.findAll().stream()
                .collect(Collectors.toMap(Club::getId, Function.identity()));
        List<ClubMembership> raw = membershipRepo.findAllByOrderByCreatedAtDesc();

        List<Map<String, Object>> rows = raw.stream().map(m -> {
            Club c = clubMap.get(m.getClubId());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", m.getId());
            item.put("clubId", m.getClubId());
            item.put("clubName", c != null ? c.getName() : "CLB #" + m.getClubId());
            item.put("scheduleText", c != null ? c.getScheduleText() : "-");
            item.put("userId", m.getUserId());
            item.put("userName", m.getUserName());
            item.put("userEmail", m.getUserEmail());
            item.put("phone", m.getPhone());
            item.put("note", m.getNote());
            item.put("status", m.getStatus());
            item.put("createdAt", m.getCreatedAt());
            return item;
        }).toList();

        long pendingCount = rows.stream().filter(r -> "PENDING".equals(r.get("status"))).count();
        long approvedCount = rows.stream().filter(r -> "APPROVED".equals(r.get("status"))).count();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("requests", rows);
        res.put("pendingCount", pendingCount);
        res.put("approvedCount", approvedCount);
        return res;
    }

    @PatchMapping("/requests/{reqId}/approve")
    @Transactional
    public ClubMembership approveRequest(@PathVariable Long reqId) {
        ClubMembership m = membershipRepo.findById(reqId)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy yêu cầu #" + reqId));
        m.setStatus("APPROVED");
        ClubMembership saved = membershipRepo.save(m);
        eventBroker.publish("CLUB_UPDATED", "Admin vừa duyệt yêu cầu gia nhập CLB");
        return saved;
    }

    @PatchMapping("/requests/{reqId}/reject")
    @Transactional
    public ClubMembership rejectRequest(@PathVariable Long reqId) {
        ClubMembership m = membershipRepo.findById(reqId)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy yêu cầu #" + reqId));
        m.setStatus("REJECTED");
        ClubMembership saved = membershipRepo.save(m);
        eventBroker.publish("CLUB_UPDATED", "Admin vừa từ chối yêu cầu gia nhập CLB");
        return saved;
    }
}
