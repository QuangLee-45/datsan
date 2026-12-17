package com.example.booking.repository;

import com.example.booking.entity.UserFeedback;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface UserFeedbackRepository extends JpaRepository<UserFeedback, Long> {

    List<UserFeedback> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<UserFeedback> findByUserIdAndKindOrderByCreatedAtDesc(Long userId, String kind);

    List<UserFeedback> findAllByOrderByCreatedAtDesc();
}
