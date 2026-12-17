package com.example.booking.repository;

import com.example.booking.entity.BookingPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingPaymentRepository extends JpaRepository<BookingPayment, Long> {

    Optional<BookingPayment> findByBookingId(Long bookingId);

    List<BookingPayment> findByBookingIdIn(Collection<Long> bookingIds);
}
