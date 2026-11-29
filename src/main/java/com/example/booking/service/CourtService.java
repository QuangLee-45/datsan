package com.example.booking.service;

import com.example.booking.entity.Booking;
import com.example.booking.entity.Court;
import com.example.booking.repository.BookingRepository;
import com.example.booking.repository.CourtRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CourtService {

    private final CourtRepository courtRepo;
    private final BookingRepository bookingRepo;

    public Court create(Court c) {
        return courtRepo.save(c);
    }

    public List<Court> findAll() {
        return courtRepo.findAll(Sort.by(Sort.Direction.ASC, "id"));
    }

    /** Returns map of hour (6..21) -> true if free */
    public Map<Integer, Boolean> slots(Long courtId, LocalDate date) {
        if (!courtRepo.existsById(courtId)) {
            throw new NoSuchElementException("Court not found");
        }
        Set<Integer> taken = bookingRepo
                .findByCourtIdAndBookingDateAndStatus(courtId, date, "CONFIRMED")
                .stream()
                .map(Booking::getStartHour)
                .collect(Collectors.toSet());

        Map<Integer, Boolean> result = new LinkedHashMap<>();
        for (int h = 6; h < 22; h++) {
            result.put(h, !taken.contains(h));
        }
        return result;
    }
}
