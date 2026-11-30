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

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "explore_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExploreItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String category;
    private String title;
    private String subtitle;

    @Column(name = "venue_id")
    private Long venueId;

    @Column(name = "venue_name")
    private String venueName;

    private String address;
    private String city;
    private Double latitude;
    private Double longitude;
    private String sport;

    @Column(name = "tag_label")
    private String tagLabel;

    @Column(name = "skill_level")
    private String skillLevel;

    @Column(name = "court_info")
    private String courtInfo;

    @Column(name = "event_date")
    private LocalDate eventDate;

    @Column(name = "start_time")
    private String startTime;

    @Column(name = "end_time")
    private String endTime;

    @Column(name = "time_of_day")
    private String timeOfDay;

    private Integer price;

    @Column(name = "original_price")
    private Integer originalPrice;

    @Column(name = "price_unit")
    private String priceUnit;

    @Column(name = "max_spots")
    private Integer maxSpots;

    @Column(name = "base_booked")
    private Integer baseBooked;

    private String perks;

    @Column(name = "coach_or_host")
    private String coachOrHost;

    private String phone;

    @Column(name = "duration_text")
    private String durationText;

    @Column(name = "sale_period")
    private String salePeriod;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    void prePersist() {
        if (sport == null || sport.isBlank()) {
            sport = "Cầu lông";
        }
        if (price == null) {
            price = 0;
        }
        if (maxSpots == null) {
            maxSpots = 16;
        }
        if (baseBooked == null) {
            baseBooked = 0;
        }
        if (createdAt == null) {
            createdAt = LocalDateTime.now(BookingTimePolicy.VN_ZONE);
        }
    }
}
