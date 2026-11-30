package com.example.booking.repository;

import com.example.booking.entity.CourtPass;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CourtPassRepository extends JpaRepository<CourtPass, Long> {

    List<CourtPass> findAllByOrderByCreatedAtDesc();

    boolean existsByBookingIdAndStatus(Long bookingId, String status);

    List<CourtPass> findByBookingIdAndStatus(Long bookingId, String status);

    List<CourtPass> findBySellerUserIdOrBuyerUserIdOrderByCreatedAtDesc(Long sellerUserId, Long buyerUserId);
}
