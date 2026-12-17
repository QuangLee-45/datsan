package com.example.booking.entity;

import com.example.booking.service.BookingTimePolicy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_feedbacks")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class UserFeedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_name")
    private String userName;

    @Column(name = "user_email")
    private String userEmail;

    private String kind;

    @Column(name = "venue_name")
    private String venueName;

    private String subject;
    private String content;
    private String status;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (kind == null || kind.isBlank()) {
            kind = "FEEDBACK";
        }
        if (status == null || status.isBlank()) {
            status = "OPEN";
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        }
    }
}
