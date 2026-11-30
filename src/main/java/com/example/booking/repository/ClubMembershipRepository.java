package com.example.booking.repository;

import com.example.booking.entity.ClubMembership;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClubMembershipRepository extends JpaRepository<ClubMembership, Long> {

    List<ClubMembership> findByUserIdOrderByCreatedAtDesc(Long userId);

    Optional<ClubMembership> findByClubIdAndUserId(Long clubId, Long userId);

    List<ClubMembership> findAllByOrderByCreatedAtDesc();

    long countByClubIdAndStatus(Long clubId, String status);
}
