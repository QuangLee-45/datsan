package com.example.booking.service;

import com.example.booking.dto.BookingRequest;
import com.example.booking.entity.Booking;
import com.example.booking.exception.SlotAlreadyBookedException;
import com.example.booking.security.AppUserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.redisson.client.RedisException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
@Slf4j
public class BookingService {

    private final RedissonClient redisson;
    private final BookingTxService txService;

    public Booking book(BookingRequest r, AppUserPrincipal principal) {
        String lockKey = "lock:booking:%d:%s:%d"
                .formatted(r.courtId(), r.bookingDate(), r.startHour());

        RLock lock = redisson.getLock(lockKey);
        boolean acquired = false;
        try {
            // Wait up to 3s for the lock; auto-release after 10s to prevent deadlocks if app crashes
            acquired = lock.tryLock(3, 10, TimeUnit.SECONDS);
            if (!acquired) {
                throw new SlotAlreadyBookedException("Hệ thống đang bận, vui lòng thử lại");
            }
            // Transaction commits inside txService BEFORE unlock runs in finally
            return txService.createBooking(r, principal);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Bị gián đoạn khi chờ lock", e);

        } catch (RedisException e) {
            // Fallback to Layer 2 (DB partial unique index) if Redis has a transient error
            log.warn("Redis lock unavailable for key {}, falling back to DB constraint: {}", lockKey, e.getMessage());
            try {
                return txService.createBooking(r, principal);
            } catch (DataIntegrityViolationException ex) {
                throw new SlotAlreadyBookedException("Khung giờ đã có người đặt");
            }

        } catch (DataIntegrityViolationException e) {
            // Layer 2: DB unique index catches any race if lock expired or bypassed
            throw new SlotAlreadyBookedException("Khung giờ đã có người đặt");

        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                try {
                    lock.unlock();
                } catch (Exception e) {
                    log.debug("Failed to unlock {}: {}", lockKey, e.getMessage());
                }
            }
        }
    }
}
