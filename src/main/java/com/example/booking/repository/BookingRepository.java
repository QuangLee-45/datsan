package com.example.booking.repository;

import com.example.booking.entity.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    boolean existsByCourtIdAndBookingDateAndStartHourAndStatus(
            Long courtId, LocalDate date, Integer startHour, String status);

    boolean existsByCourtIdAndBookingDateAndStartHourAndStatusIn(
            Long courtId, LocalDate date, Integer startHour, Collection<String> statuses);

    List<Booking> findByCourtIdAndBookingDateAndStatus(
            Long courtId, LocalDate date, String status);

    List<Booking> findByCourtIdAndBookingDateAndStatusIn(
            Long courtId, LocalDate date, Collection<String> statuses);

    List<Booking> findByCourtIdAndBookingDateOrderByStartHourAsc(
            Long courtId, LocalDate date);

    List<Booking> findByBookingDateOrderByStartHourAsc(LocalDate date);

    List<Booking> findByUserIdOrderByBookingDateDescStartHourDesc(Long userId);

    List<Booking> findAllByOrderByCreatedAtDesc();

    boolean existsByCourtId(Long courtId);

    @Query("select count(b) from Booking b where b.courtId = :c and b.bookingDate = :d " +
            "and b.startHour = :h and b.status = 'CONFIRMED'")
    long countConfirmed(@Param("c") Long c, @Param("d") LocalDate d, @Param("h") Integer h);
}
