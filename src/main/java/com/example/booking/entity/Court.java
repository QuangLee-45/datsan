package com.example.booking.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Entity
@Table(name = "courts")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Court {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "venue_id")
    private Long venueId;

    private String name;
    private String location;

    @Column(name = "price_per_hour")
    private Integer pricePerHour;

    private Double latitude;
    private Double longitude;

    @Column(name = "google_maps_url")
    private String googleMapsUrl;

    @PrePersist
    @PreUpdate
    void ensureDefaults() {
        if (pricePerHour == null) {
            pricePerHour = 80000;
        }
        if (googleMapsUrl == null || googleMapsUrl.isBlank()) {
            if (latitude != null && longitude != null) {
                googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=" + latitude + "," + longitude;
            } else if (location != null && !location.isBlank()) {
                googleMapsUrl = "https://www.google.com/maps/search/?api=1&query="
                        + URLEncoder.encode(location, StandardCharsets.UTF_8);
            }
        }
    }
}
