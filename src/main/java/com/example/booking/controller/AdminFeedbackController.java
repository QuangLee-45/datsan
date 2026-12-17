package com.example.booking.controller;

import com.example.booking.entity.UserFeedback;
import com.example.booking.repository.UserFeedbackRepository;
import com.example.booking.service.BookingEventBroker;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/admin/feedbacks")
@RequiredArgsConstructor
@Tag(name = "Admin Feedbacks")
public class AdminFeedbackController {

    private final UserFeedbackRepository userFeedbackRepo;
    private final BookingEventBroker eventBroker;

    @GetMapping
    public List<UserFeedback> listAll() {
        return userFeedbackRepo.findAllByOrderByCreatedAtDesc();
    }

    @PutMapping("/{id}/resolve")
    @Transactional
    public UserFeedback resolve(@PathVariable Long id) {
        UserFeedback fb = userFeedbackRepo.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy góp ý/khiếu nại #" + id));
        fb.setStatus("RESOLVED");
        UserFeedback saved = userFeedbackRepo.save(fb);
        eventBroker.publish("FEEDBACK_UPDATED", "Admin đã xử lý góp ý/khiếu nại");
        return saved;
    }
}
