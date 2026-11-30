package com.example.booking.repository;

import com.example.booking.entity.ExploreItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ExploreItemRepository extends JpaRepository<ExploreItem, Long> {
    List<ExploreItem> findByCategoryOrderByIdAsc(String category);
}
