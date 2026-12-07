# Kịch bản demo OneSpace

Thời lượng khoảng 6 phút. Build release mặc định nói chuyện với server thật; có thêm bản offline dự phòng (ký bằng khoá debug để cài thẳng). R8 chỉ bật khi build bình thường (~6 MB); máy ít RAM dùng `-Ponespace.minify=false` (~19 MB).

| Bản | Build | Khi nào dùng |
|---|---|---|
| Server (mặc định) | `./gradlew :app:assembleRelease` | Trỏ `http://10.0.2.2:8080/v1/` (emulator). Đổi host bằng `-Ponespace.apiBaseUrl=http://<IP>:8080/v1/`. |
| Offline (backend giả) | `./gradlew :app:assembleRelease -Ponespace.offline=true` | Cài là chạy, không cần server; mọi tính năng trừ đồng bộ tài khoản. |

APK ra ở `app/build/outputs/apk/release/app-release.apk`; build bản nào thì đổi tên ngay (`onespace-offline.apk`, `onespace-server.apk`) vì hai lần build ghi cùng một file. Hoặc build sẵn cả hai vào `demo-apk/`:

```bash
scripts/build_demo_apks.sh
# điện thoại qua USB: ONESPACE_API_URL=http://127.0.0.1:8080/v1/ scripts/build_demo_apks.sh
# máy ít RAM: ONESPACE_GRADLE_ARGS='-Dorg.gradle.jvmargs=-Xmx1024m -Pkotlin.daemon.jvmargs=-Xmx128m -Ponespace.minify=false'
```

Debug/Android Studio vẫn dùng backend giả mặc định; muốn debug với server thì `./gradlew :app:installDebug -Ponespace.apiBaseUrl=...`.

Emulator dùng IP `10.0.2.2`. Điện thoại thật có hai cách:
- **USB (khuyến nghị)**: `adb reverse tcp:8080 tcp:8080`, build với `-Ponespace.apiBaseUrl=http://127.0.0.1:8080/v1/` — không cần sửa file cấu hình mạng.
- **Wi-Fi**: dùng IP LAN của laptop (ví dụ `192.168.1.20`); thêm IP này vào `app/src/main/res/xml/network_security_config.xml` (HTTP chỉ được phép tới các địa chỉ liệt kê ở đó) rồi build lại.

## Chuẩn bị (trước giờ demo)

1. Server (bỏ qua nếu dùng bản offline):
   ```bash
   cd backend
   docker compose up -d                 # PostgreSQL; bỏ qua nếu dùng H2 mặc định
   tools/make-sample-media.sh media 5   # hoặc tools/make-sample-media-docker.sh; "all" để sinh cả bộ
   DB_URL=jdbc:postgresql://localhost:5432/onespace DB_USER=onespace DB_PASSWORD=onespace \
   MEDIA_DIR=media PUBLIC_BASE_URL=http://10.0.2.2:8080 ../gradlew -p . run
   ```
   Không có Docker/Postgres thì bỏ `DB_URL/DB_USER/DB_PASSWORD`: server dùng H2 file `backend/data/onespace`. Luôn đặt `PUBLIC_BASE_URL=http://10.0.2.2:8080` khi có media local, nếu không emulator sẽ cố tải từ `localhost`. Media nằm trong `backend/media/` và **không commit** (gitignore); máy demo khác cần chạy lại script sinh media.
   Kiểm tra: `curl http://localhost:8080/health` trả `ok`; `curl "http://localhost:8080/v1/catalog/videos?limit=1"` trả JSON với `hasMore: true` (DB có 50 video).
2. Build + cài APK (bản server mặc định):
   ```bash
   ./gradlew :app:assembleRelease
   adb install -r app/build/outputs/apk/release/app-release.apk
   ```
3. Mở app, đi qua onboarding, đăng nhập (ô mặc định là Số điện thoại):
   - SĐT: `0901234567` / `secret1` (lần đầu server tự tạo tài khoản), hoặc
   - email: chuyển tab **Email**, dùng `demo@onespace.vn` / `secret1`.
   - OTP demo là `123456`; server chỉ ghi mã ra log, không gửi SMS.
4. Tải sẵn 1 bài hát (nút tải trong trình phát) để demo offline.
5. Mở sẵn terminal để xem dữ liệu server:
   ```bash
   cd backend
   docker compose exec db psql -U onespace -d onespace -c "select type, count(*) from content_items group by type;"
   docker compose exec db psql -U onespace -d onespace -c "select source, amount from point_entries order by id desc limit 10;"
   docker compose exec db psql -U onespace -d onespace -c "select name, version from playlists;"
   ```
   Nếu dùng H2 hoặc không có psql, dùng `curl http://localhost:8080/v1/me/points -H "Authorization: Bearer <token>"` sau khi lấy token từ app/log.

   Reset DB khi cần diễn lại từ đầu: `tools/reset-demo.sh` (xoá H2 + volume Postgres), rồi chạy server lại để Flyway seed lại.

## Kịch bản

| Phút | Thao tác | Nói gì (ứng với phần nào trong report) |
|---|---|---|
| 0:00 | Mở app → Trang chủ: điểm, chuỗi ngày, 3 nhiệm vụ, đề xuất | Bốn phân hệ trong một app; điều hướng 5 tab (sơ đồ điều hướng) |
| 0:40 | Tab Nhạc → phát "Nắng sớm" → về Trang chủ → khoá màn hình | Phát nền bằng MediaSessionService, điều khiển trên thông báo; nhiệm vụ "Nghe 1 bài nhạc" tự hoàn thành, +20 điểm |
| 1:30 | Tab Video → mở một video → kéo cửa sổ nổi sang tab khác | Một nguồn tiếng tại một thời điểm (SessionCoordinator); floating video |
| 2:15 | Tab Tin → mở bài → Nghe (TTS) → thêm vào playlist | Siêu playlist trộn video, nhạc, bài báo |
| 3:00 | Tài khoản → Danh sách phát → Phát playlist trộn | Hàng đợi chạy lần lượt; đến bài báo thì đọc rồi tự chuyển |
| 3:40 | Trò chơi → 2048 vài nước → tắt hẳn app → mở lại | Ván dở lưu trong Room, khôi phục sau khi tiến trình bị huỷ |
| 4:20 | Bật chế độ máy bay (hoặc Cài đặt → Mô phỏng mất mạng) → tab Tin, Nhạc, phát bài đã tải | Offline-first: UI đọc Room, mạng chỉ làm mới cache; tệp tải về phát không cần mạng |
| 5:00 | *(Bản server)* Tắt chế độ máy bay → terminal: `select source, amount from point_entries;` và `select name, version from playlists;` | Đồng bộ: outbox event idempotent theo eventId; điểm tiêu ghi âm trong ledger; playlist có version, xung đột 409 được gộp |
| 5:40 | Mở `docs/` hoặc slide kiến trúc | Module/tầng, verifyArchitecture chặn phụ thuộc sai |

Nếu dùng bản offline, bỏ dòng 5:00 và nói: "bản này dùng backend giả cùng hợp đồng API; server thật nằm trong thư mục `backend/`" (có thể mở `backend/src/main/resources/db/migration/V1__init.sql` cho xem schema).

## Phương án dự phòng

- **Mất Wi-Fi ở phòng demo**: dùng bản offline. Nội dung mẫu và backend giả nằm trong app; video/nhạc mẫu cần mạng, trừ bài đã tải về.
- **Server không kết nối được**: app vẫn chạy từ cache Room; event nằm trong outbox và tự gửi khi có lại mạng. Chuyển sang bản offline nếu danh sách trống.
- **OTP bị giới hạn 5 mã/giờ**: dùng đăng nhập mật khẩu (`demo@onespace.vn` / `secret1`), hoặc khởi động lại server để reset challenge/rate-limit trong bộ nhớ.
- **Điện thoại không có giọng tiếng Việt**: TTS phát bản âm thanh mẫu đóng gói sẵn trong APK (`core/media/res/raw/sample_reading.mp3`) nên chạy được cả khi không có mạng; nói rõ đây là giới hạn của máy, không phải lỗi luồng.
- **Muốn cho xem xung đột 409**: sửa playlist bằng `curl -X PUT .../v1/me/playlists/<id>` với `version` hiện tại, rồi thêm một bài vào cùng playlist trên điện thoại; log server hiện `409 Conflict` rồi `200 OK`, playlist trên server chứa cả hai thay đổi.
