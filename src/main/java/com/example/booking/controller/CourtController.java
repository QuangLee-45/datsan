package com.example.booking.controller;

import com.example.booking.dto.CourtScheduleResponse;
import com.example.booking.entity.Court;
import com.example.booking.security.AppUserPrincipal;
import com.example.booking.service.CourtService;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import java.util.Map;

@RestController
@RequestMapping("/api/courts")
@RequiredArgsConstructor
@Tag(name = "Courts")
public class CourtController {

    private final CourtService courtService;

    @PostMapping
    public Court create(@RequestBody Court court) {
        return courtService.create(court);
    }

    @PutMapping("/{id}")
    public Court update(@PathVariable Long id, @RequestBody Court court) {
        return courtService.update(id, court);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        courtService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping
    public List<Court> list() {
        return courtService.findAll();
    }

    @GetMapping("/schedule")
    public List<CourtScheduleResponse> schedule(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal AppUserPrincipal principal) {
        return courtService.schedule(date, principal);
    }

    @GetMapping("/{id}/slots")
    public Map<Integer, Boolean> slots(
            @PathVariable Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return courtService.slots(id, date);
    }
}
