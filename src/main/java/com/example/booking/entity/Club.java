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
@Table(name = "clubs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Club {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String sport;

    @Column(name = "venue_name")
    private String venueName;

    private String address;
    private String city;
    private Double latitude;
    private Double longitude;

    @Column(name = "schedule_text")
    private String scheduleText;

    @Column(name = "time_of_day")
    private String timeOfDay;

    @Column(name = "skill_level")
    private String skillLevel;

    @Column(name = "fee_per_session")
    private Integer feePerSession;

    private String perks;
    private String slogan;

    @Column(name = "badge_text")
    private String badgeText;

    @Column(name = "base_members")
    private Integer baseMembers;

    private Boolean featured;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (sport == null || sport.isBlank()) {
            sport = "Cầu lông";
        }
        if (timeOfDay == null || timeOfDay.isBlank()) {
            timeOfDay = "Tối";
        }
        if (skillLevel == null || skillLevel.isBlank()) {
            skillLevel = "Mọi trình độ";
        }
        if (feePerSession == null) {
            feePerSession = 60000;
        }
        if (badgeText == null || badgeText.isBlank()) {
            badgeText = "CLB tích cực";
        }
        if (baseMembers == null) {
            baseMembers = 10;
        }
        if (featured == null) {
            featured = true;
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        }
    }
}
