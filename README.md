# Đồng Hồ Nổi TV (Android TV / Google TV)

Ứng dụng **đồng hồ nổi (Floating Overlay Clock)** chạy đè lên YouTube, Netflix, FPT Play, trình duyệt và mọi ứng dụng trên **Android TV / Google TV**.

## Tính năng chính

- **4 kiểu đồng hồ vẽ bằng Canvas mượt mà, sắc nét ở mọi độ phân giải (720p / 1080p / 4K):**
  1. **Số LED (Digital)** — Màn hình LED 7 đoạn có nét mờ nền và ánh sáng dịu.
  2. **Kim cổ điển (Analog)** — Mặt đồng hồ tròn 60 vạch chia, kim dạ quang và ô ngày tháng.
  3. **Lật số (Flip Clock)** — Phong cách retro với hiệu ứng lật 3D khi nhảy số.
  4. **Tối giản (Minimal Glass)** — Khung kính mờ hiện đại, gọn gàng, không che khuất nội dung.
- **Tùy chỉnh kích cỡ & hiển thị trực tiếp:**
  - Kích cỡ: **60% → 250%** (có nút nhanh Nhỏ / Vừa / Lớn / Cực lớn).
  - Độ mờ (trong suốt): **20% → 100%**.
  - 8 màu sắc nổi bật + 4 chế độ nền (`Mặc định`, `Trong suốt`, `Kính mờ`, `Nền tối`).
  - Lưới **9 vị trí** trên màn hình + tinh chỉnh lề ngang `X` và lề dọc `Y`.
  - Chuyển đổi **24 giờ / 12 giờ**, bật/tắt **giây**, bật/tắt **ngày & thứ tiếng Việt**.
- **Tối ưu cho TV:**
  - Giao diện 2 cột có **khung xem trước trực tiếp 16:9**.
  - Hỗ trợ đầy đủ điều khiển bằng **remote D-pad** (lên/xuống/trái/phải/OK).
  - Mặc định cho phép bấm xuyên qua đồng hồ để thao tác TV bình thường (`FLAG_NOT_TOUCHABLE`).
  - **Chống lưu ảnh OLED** (tự dịch chuyển nhẹ 2–3dp mỗi phút).
  - Tùy chọn **tự bật khi khởi động TV** và **kéo thả bằng chuột / air-mouse**.

## File APK đã build sẵn

Sau khi build bằng Gradle:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Cách cài lên Android TV / Google TV

### Cách 1: Cài qua ADB (khuyến nghị)

1. Trên TV: vào **Cài đặt → Hệ thống → Giới thiệu → nhấn "Bản dựng (Build)" 7 lần** để bật Tùy chọn nhà phát triển.
2. Bật **Gỡ lỗi USB / Gỡ lỗi qua mạng (ADB Debugging)**.
3. Trên máy tính cùng mạng Wi-Fi, chạy:

```bash
adb connect <IP_CUA_TV>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

4. Cấp quyền hiển thị đè lên ứng dụng khác (đặc biệt hữu ích nếu TV ẩn mục này trong Cài đặt):

```bash
adb shell appops set vn.tvfloatingclock.app SYSTEM_ALERT_WINDOW allow
```

### Cách 2: Cài qua USB

Copy file `app-debug.apk` vào USB, cắm vào TV rồi mở bằng ứng dụng quản lý file (như *Send Files to TV* / *File Commander* / *TV File Manager*) để cài đặt.

## Tự build lại từ mã nguồn

```bash
# Yêu cầu JDK 17+ và Android SDK (compileSdk 35)
gradle assembleDebug
```

Hoặc mở trực tiếp thư mục `TVFloatingClock` bằng **Android Studio**.

## Phiên bản Web HTML (không cần cài APK)

Repo còn kèm sẵn file [`tv_clock_web.html`](tv_clock_web.html) hoạt động **100% offline (không cần mạng / CDN)**, có đầy đủ 4 kiểu đồng hồ, chỉnh kích cỡ/độ mờ/màu/vị trí, kéo thả và phím tắt TV (`1–4`, `+/−`, `←↑→↓`, `F`, `H`/`Space`).

Mở nhanh trên trình duyệt TV:
```bash
python3 -m http.server 8080
```
Sau đó truy cập `http://<IP_MAY_TINH>:8080/tv_clock_web.html` trên trình duyệt Smart TV.
