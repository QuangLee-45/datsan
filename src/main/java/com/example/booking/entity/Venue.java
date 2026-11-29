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
@Table(name = "venues")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Venue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String address;

    @Column(name = "open_hours")
    private String openHours;

    private Double latitude;
    private Double longitude;

    @Column(name = "google_maps_url")
    private String googleMapsUrl;

    @PrePersist
    @PreUpdate
    void ensureDefaults() {
        if (openHours == null || openHours.isBlank()) {
            openHours = "06:00 - 22:00";
        }
        if (googleMapsUrl == null || googleMapsUrl.isBlank()) {
            if (latitude != null && longitude != null) {
                googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=" + latitude + "," + longitude;
            } else if (address != null && !address.isBlank()) {
                googleMapsUrl = "https://www.google.com/maps/search/?api=1&query="
                        + URLEncoder.encode(address, StandardCharsets.UTF_8);
            }
        }
    }
}
