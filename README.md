# 🏸 Hệ thống Đặt sân cầu lông online – chống đặt trùng (Concurrency), Google OAuth2, RBAC & Google Maps

Ứng dụng web đặt sân cầu lông theo khung giờ 1 tiếng (6h–22h) với giao diện trực quan lấy cảm hứng từ Alobo, hỗ trợ **đăng nhập Google (Gmail) OAuth2**, **phân quyền ADMIN / USER / GUEST**, **liên kết bản đồ Google Maps** cho từng sân và **chống đặt trùng 2 lớp** bằng **Redis Distributed Lock (Redisson)** + **PostgreSQL Partial Unique Index**.

## Liên kết triển khai

- **Web App (Live):** https://datsan-0xq6.onrender.com/
- **Swagger UI (Live):** https://datsan-0xq6.onrender.com/swagger-ui.html
- **Blueprint:** [render.yaml](render.yaml) (`datsan` Docker Web Service + `datsan-db` PostgreSQL + `datsan-redis` Key Value, Free plan, Singapore)

## Kiến trúc 2 lớp phòng thủ & Bảo mật

```
Trình duyệt (index.html + JS)
        │  Session Cookie (Google OAuth2 OIDC hoặc Email/Mật khẩu)
        ▼
Spring Security (RBAC: ADMIN / USER / GUEST)
        │
        ├──► [Lớp 1] Redis Distributed Lock (Redisson) theo lock:booking:{courtId}:{date}:{hour}
        │              └─► Mở transaction kiểm tra & lưu DB (commit TRƯỚC khi unlock)
        │
        └──► [Lớp 2] PostgreSQL Partial Unique Index
                       └─► UNIQUE (court_id, booking_date, start_hour) WHERE status = 'CONFIRMED'
```

## Phân quyền 3 vai trò (GUEST / USER / ADMIN)

| Vai trò | Quyền hạn |
|---------|-----------|
| **GUEST** (chưa đăng nhập) | Xem danh sách sân, vị trí Google Maps, bảng giá và lịch trống/đã đặt (ẩn thông tin cá nhân của người đặt) |
| **USER** (Gmail / tài khoản thường) | Đặt sân thật (`POST /api/bookings`, nhận mã đơn `DS-XXXXXX`), xem `Lịch của tôi` (`GET /api/bookings/my`), xem/huỷ đơn của chính mình (`DELETE /api/bookings/{id}`) |
| **ADMIN** (quản trị viên) | Toàn quyền `USER` + **Bảng điều khiển Quản trị** (thêm/sửa/xoá sân, xem & huỷ mọi đơn đặt + doanh thu qua `/api/admin/bookings`, phân quyền `USER`/`ADMIN` qua `/api/admin/users`) |

**Tài khoản demo seed sẵn:**
- Admin: `admin@datsan.vn` / `Admin@123`
- User: `demo.user@gmail.com` / `User@123`

## Cấu hình đăng nhập Gmail (Google OAuth2) trên Render

Trong **Google Cloud Console → APIs & Services → Credentials → OAuth 2.0 Client IDs**:
- **Authorized JavaScript origins:** `https://datsan-0xq6.onrender.com`
- **Authorized redirect URIs:** `https://datsan-0xq6.onrender.com/login/oauth2/code/google`

Sau đó thêm vào mục **Environment** của service `datsan` trên Render:
- `GOOGLE_CLIENT_ID` = `<Client ID từ Google Cloud>`
- `GOOGLE_CLIENT_SECRET` = `<Client Secret từ Google Cloud>`
- `ADMIN_EMAILS` = `quangphulecntt@gmail.com,admin@datsan.vn` (danh sách Gmail tự động gán quyền `ADMIN` khi đăng nhập)

## Danh sách API chính

| Method | Endpoint | Quyền | Mô tả |
|--------|----------|-------|-------|
| `GET` | `/health` | Public | Health check (`{"status":"UP"}`) |
| `GET` | `/api/auth/me` | Public | Trạng thái đăng nhập & Google OAuth2 |
| `POST` | `/api/auth/login` | Public | Đăng nhập Email/Mật khẩu |
| `POST` | `/api/auth/register` | Public | Đăng ký tài khoản mới (`USER`) |
| `POST` | `/api/auth/logout` | Public | Đăng xuất |
| `GET` | `/api/courts`, `/api/courts/schedule?date=` | Public | Danh sách sân (kèm toạ độ Google Maps) & lịch ngày |
| `POST` / `PUT` / `DELETE` | `/api/courts` | `ADMIN` | Tạo, cập nhật, xoá sân |
| `POST` | `/api/bookings` | Authenticated | Đặt sân (chống trùng, trả `201` hoặc `409`) |
| `DELETE` | `/api/bookings/{id}` | Chủ booking hoặc `ADMIN` | Huỷ booking (`204`, trả `403` nếu không đủ quyền) |
| `GET` / `PATCH` | `/api/admin/users/**` | `ADMIN` | Xem danh sách & đổi quyền `ADMIN`/`USER` |

## Chạy toàn bộ hệ thống bằng Docker Compose

```bash
docker compose up --build
```

## Chạy Load Test đồng thời (100 threads với `threading.Barrier`)

```bash
pip install requests
python scripts/load_test.py
# Hoặc truyền URL / số request tuỳ chọn:
python scripts/load_test.py https://datsan-0xq6.onrender.com 100
```

## Kết quả Benchmark (100 request đồng thời vào 1 slot)

| Môi trường | 201 Created | 409 Conflict | Lỗi khác | Tổng thời gian | Latency TB / max | Booking trùng DB |
|------------|:-----------:|:------------:|:--------:|:--------------:|:----------------:|:----------------:|
| Local (Docker Compose) | **1** | **99** | **0** | 1.31s | 832ms / 1278ms | **0** |
| Render Live (Free tier, Singapore) | **1** | **99** | **0** | 11.49s | 8712ms / 11403ms | **0** |
