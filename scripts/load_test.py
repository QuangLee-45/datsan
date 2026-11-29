import os
import sys
import threading
import time
from collections import Counter

import requests

if hasattr(sys.stdout, "reconfigure"):
    sys.stdout.reconfigure(encoding="utf-8")

BASE = os.environ.get("BASE_URL", sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").rstrip("/")
N = int(os.environ.get("N", sys.argv[2] if len(sys.argv) > 2 else "100"))
LOGIN_EMAIL = os.environ.get("LOGIN_EMAIL", "admin@datsan.vn")
LOGIN_PASSWORD = os.environ.get("LOGIN_PASSWORD", "Admin@123")
DATE = "2026-12-25"
HOUR = 19  # giờ vàng 19h–20h

# 0. Đăng nhập để lấy session cookie (yêu cầu RBAC: ADMIN tạo sân, authenticated đặt sân)
session = requests.Session()
login_resp = session.post(
    f"{BASE}/api/auth/login",
    json={"email": LOGIN_EMAIL, "password": LOGIN_PASSWORD},
    timeout=30,
)
login_resp.raise_for_status()
cookies = session.cookies.get_dict()

# 1. Tạo sân mới cho mỗi lần test (tránh dính dữ liệu cũ)
court_resp = session.post(
    f"{BASE}/api/courts",
    json={
        "name": f"Sân test {int(time.time())}",
        "location": "Nhà thi đấu Phú Thọ, Quận 11, TP.HCM",
        "pricePerHour": 80000,
        "latitude": 10.7688,
        "longitude": 106.6573,
    },
    timeout=30,
)
court_resp.raise_for_status()
court = court_resp.json()
court_id = court["id"]
print(f"Target = {BASE} | User = {LOGIN_EMAIL} | Court id = {court_id} | Requests = {N}")

barrier = threading.Barrier(N)
results, latencies = [], []
lock = threading.Lock()


def worker(i):
    body = {
        "courtId": court_id,
        "userName": f"user{i}",
        "bookingDate": DATE,
        "startHour": HOUR,
    }
    barrier.wait()  # tất cả đợi ở đây rồi bắn cùng lúc
    t0 = time.perf_counter()
    try:
        r = requests.post(f"{BASE}/api/bookings", json=body, cookies=cookies, timeout=30)
        code = r.status_code
    except Exception:
        code = "ERR"
    dt = (time.perf_counter() - t0) * 1000
    with lock:
        results.append(code)
        latencies.append(dt)


threads = [threading.Thread(target=worker, args=(i,)) for i in range(N)]
start = time.perf_counter()
for t in threads:
    t.start()
for t in threads:
    t.join()
total = time.perf_counter() - start

# 2. Thống kê
c = Counter(results)
print("\n===== KẾT QUẢ =====")
print(f"Tổng request      : {N}")
print(f"201 Created       : {c.get(201, 0)}")
print(f"409 Conflict      : {c.get(409, 0)}")
print(f"Lỗi khác (4xx/5xx): {N - c.get(201, 0) - c.get(409, 0)}")
print(f"Tổng thời gian    : {total:.2f}s")
print(f"Latency TB / max  : {sum(latencies) / len(latencies):.0f}ms / {max(latencies):.0f}ms")

# 3. Đối chiếu với trạng thái thật trong hệ thống
slots = requests.get(f"{BASE}/api/courts/{court_id}/slots", params={"date": DATE}, timeout=30).json()
print(f"Slot {HOUR}h còn trống? {slots[str(HOUR)]}  (mong đợi: False)")

ok = c.get(201, 0) == 1 and c.get(409, 0) == N - 1 and slots[str(HOUR)] is False
print("\n✅ PASS: đúng 1 người đặt thành công, 0 trùng lịch" if ok else "\n❌ FAIL")
sys.exit(0 if ok else 1)
