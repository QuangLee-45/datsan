package com.example.booking.repository;

import com.example.booking.entity.ExploreRegistration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExploreRegistrationRepository extends JpaRepository<ExploreRegistration, Long> {
    Optional<ExploreRegistration> findByItemIdAndUserId(Long itemId, Long userId);
    List<ExploreRegistration> findByUserId(Long userId);
}
