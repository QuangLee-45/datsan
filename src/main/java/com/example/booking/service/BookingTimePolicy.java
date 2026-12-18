package com.example.booking.service;

import com.example.booking.entity.Booking;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Enforces Vietnam timezone (Asia/Ho_Chi_Minh) and the 1-hour-before-start rule for USER bookings and cancellations.
 */
@Component
public class BookingTimePolicy {

    public static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    public static final List<String> ACTIVE_STATUSES = List.of("PENDING", "CONFIRMED");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy");

    public LocalDateTime nowVn() {
        return LocalDateTime.now(VN_ZONE);
    }

    public LocalDate todayVn() {
        return LocalDate.now(VN_ZONE);
    }

    public LocalTime timeVn() {
        return LocalTime.now(VN_ZONE);
    }

    public LocalDateTime slotStart(LocalDate bookingDate, int startHour) {
        return LocalDateTime.of(bookingDate, LocalTime.of(startHour, 0));
    }

    public void validateCanBook(LocalDate bookingDate, int startHour, boolean isAdmin) {
        if (bookingDate == null) {
            throw new IllegalArgumentException("Vui lòng chọn ngày đặt sân");
        }
        LocalDateTime now = nowVn();
        LocalDateTime start = slotStart(bookingDate, startHour);
        if (isAdmin) {
            if (bookingDate.isBefore(todayVn()) || now.isAfter(start.plusHours(1))) {
                throw new IllegalArgumentException("Không thể đặt khung giờ đã kết thúc trong quá khứ");
            }
            return;
        }
        LocalDateTime deadline = start.minusHours(1);
        if (now.isAfter(deadline)) {
            throw new IllegalArgumentException(
                    "Người chơi chỉ được đặt sân trước giờ hoạt động ít nhất 1 tiếng (hạn cuối: "
                            + deadline.format(FMT) + ")"
            );
        }
    }

    public void validateCanCancel(Booking booking, boolean isAdmin) {
        if ("CANCELLED".equals(booking.getStatus())) {
            throw new IllegalStateException("Đơn đặt sân này đã bị huỷ trước đó");
        }
        if (isAdmin) {
            return;
        }
        if ("CONFIRMED".equals(booking.getStatus())) {
            throw new IllegalStateException(
                    "Đơn đã được Admin duyệt xác nhận nên không thể tự huỷ. Bạn có thể dùng chức năng Pass sân hoặc liên hệ Admin."
            );
        }
        LocalDateTime deadline = slotStart(booking.getBookingDate(), booking.getStartHour()).minusHours(1);
        if (nowVn().isAfter(deadline)) {
            throw new IllegalArgumentException(
                    "Người chơi chỉ được huỷ sân trước giờ hoạt động ít nhất 1 tiếng (hạn cuối: "
                            + deadline.format(FMT) + ")"
            );
        }
    }
}
