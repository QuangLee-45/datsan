# 🏸 Hệ thống Đặt sân cầu lông online – chống đặt trùng (Concurrency)

Ứng dụng web đặt sân cầu lông theo khung giờ 1 tiếng (6h–22h), giải quyết bài toán nhiều người cùng đặt một sân vào giờ cao điểm bằng **2 lớp phòng thủ**: **Redis Distributed Lock (Redisson)** kết hợp **PostgreSQL Partial Unique Index**.

## Kiến trúc 2 lớp phòng thủ

```
Trình duyệt (index.html + JS)
        │  fetch() REST API (cùng origin)
        ▼
Spring Boot 3 (:8080) ── phục vụ UI (/), API (/api/**), Swagger (/swagger-ui.html)
        │
        ├──► [Lớp 1] Redis Distributed Lock (Redisson) theo lock:booking:{courtId}:{date}:{hour}
        │              └─► Mở transaction kiểm tra & lưu DB (commit TRƯỚC khi unlock)
        │
        └──► [Lớp 2] PostgreSQL Partial Unique Index
                       └─► UNIQUE (court_id, booking_date, start_hour) WHERE status = 'CONFIRMED'
```

- **Lớp 1 – Redis Lock (`BookingService`):** Chỉ 1 request được vào vùng găng cho mỗi `(sân, ngày, giờ)` tại một thời điểm, giảm tải cho DB và phản hồi nhanh.
- **Tách bean Lock & Transaction (`BookingService` → `BookingTxService`):** Đảm bảo DB transaction commit xong hoàn toàn trước khi `lock.unlock()` được gọi trong `finally`.
- **Lớp 2 – Partial Unique Index (`schema.sql`):** Chốt chặn cuối cùng ở DB nếu lock hết hạn hoặc Redis gặp sự cố. Khi booking chuyển sang `CANCELLED`, slot đó được giải phóng để người khác đặt lại.

## Danh sách API

| Method | Endpoint | Mô tả |
|--------|----------|-------|
| `GET` | `/health` | Health check (`{"status":"UP"}`) |
| `POST` | `/api/courts` | Tạo sân mới |
| `GET` | `/api/courts` | Danh sách sân (đã seed sẵn 4 sân mẫu) |
| `GET` | `/api/courts/{id}/slots?date=YYYY-MM-DD` | Trạng thái trống/đã đặt theo từng giờ (6h–21h) |
| `POST` | `/api/bookings` | Đặt sân (chống trùng, trả `201` hoặc `409 Conflict`) |
| `GET` | `/api/bookings/{id}` | Chi tiết booking |
| `GET` | `/api/bookings?courtId=&date=` | Danh sách booking theo sân và ngày |
| `DELETE` | `/api/bookings/{id}` | Huỷ booking (`CANCELLED`) |

## Chạy toàn bộ hệ thống bằng Docker Compose

```bash
docker compose up --build
```

Sau khi khởi động thành công:
- Giao diện web đặt sân: `http://localhost:8080/`
- Swagger UI: `http://localhost:8080/swagger-ui.html`
- Health check: `http://localhost:8080/health`

## Chạy Load Test đồng thời (100 threads với `threading.Barrier`)

```bash
pip install requests
python scripts/load_test.py
# Hoặc truyền URL / số request tuỳ chọn:
python scripts/load_test.py http://localhost:8080 100
```

## Kết quả Benchmark (100 request đồng thời vào 1 slot)

| Môi trường | 201 Created | 409 Conflict | Lỗi 5xx | Tổng thời gian | Latency TB / max | Booking trùng DB |
|------------|:-----------:|:------------:|:-------:|:--------------:|:----------------:|:----------------:|
| Local (Docker Compose) | **1** | **99** | **0** | 1.31s | 832ms / 1278ms | **0** |
| Render Live (Free tier, Singapore) | **1** | **99** | **0** | 11.49s | 8712ms / 11403ms | **0** |

## Triển khai lên Render

- **Web App (Live):** https://datsan-0xq6.onrender.com/
- **Swagger UI (Live):** https://datsan-0xq6.onrender.com/swagger-ui.html
- **Blueprint:** [render.yaml](render.yaml) (Web Service Docker `datsan` + PostgreSQL `datsan-db` + Key Value `datsan-redis`, Free plan, region `singapore`)

Project hỗ trợ sẵn biến môi trường của Render thông qua `RenderEnvironmentPostProcessor` và `RedissonConfig`:
- `PORT` (tự động nhận từ Render)
- `DATABASE_URL` (PostgreSQL của Render — tự động chuyển từ `postgres://` sang `jdbc:postgresql://` + `sslmode=require` cho host `*.render.com`)
- `REDIS_URL` (Render Key Value — tự động cấu hình cho Redisson)
- Health Check Path: `/health`

## Câu hỏi phỏng vấn thường gặp

- **Tại sao không dùng `synchronized`?** Vì `synchronized` chỉ khoá trong phạm vi 1 JVM; khi scale nhiều instance sẽ mất tác dụng → cần distributed lock như Redis.
- **Tại sao phải tách bean giữa Lock và `@Transactional`?** Nếu đặt `@Transactional` cùng method với `lock/unlock`, lock có thể được nhả trước khi Spring commit transaction, khiến request kế tiếp đọc phải dữ liệu chưa commit.
- **Tại sao cần cả Redis Lock lẫn Unique Index?** Redis lock giảm tải DB và ngăn tranh chấp ở tầng ứng dụng; Partial Unique Index là chốt chặn cuối cùng bảo toàn tính toàn vẹn dữ liệu ngay cả khi lock hết hạn hoặc Redis gián đoạn.
