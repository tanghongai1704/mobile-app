# OneSpace – bộ ảnh & checklist validation

Mở **[index.html](index.html)** để xem toàn bộ ảnh dạng gallery (hoặc mở trực tiếp từng file trong `app/` và `server/`).

## Nguồn ảnh

- `app/` — render **source hiện tại** bằng Robolectric screenshot tests (`ThemeScreenshotTest`, `GamesScreenshotTest`, `LanguageScreenshotTest`, `DetailScreenshotTest`, `FloatingVideoTest`, `FeedbackScreenshotTest`). Light theme, fake backend. Ảnh này chứng minh UI hiện tại render được, không dùng ảnh theme cũ trong `docs/screenshots`.
- `server/` — chụp từ **emulator + backend thật** (`backend/` H2 + `MEDIA_DIR=media`): login, catalog, media local, news quiz, account. Đây là bằng chứng app chạy với server thật, không phải mock.

## Checklist chức năng

Ký hiệu: ✅ có ảnh hiện tại · 🟡 có code/test nhưng không có ảnh riêng · ⛔ bị chặn môi trường.

### Onboarding / Auth
- ✅ Welcome + chọn sở thích: `app/01`, `app/02`, `server/01`, `server/02`
- ✅ Login email/SĐT, password/OTP, guest: `app/03`, `server/03`
- ✅ Session/token refresh/logout/guest: code + test `data:auth`
- ✅ OTP 5 phút/5 lần/5 mã/giờ, bcrypt, token hash: backend test
- 🟡 Google login: chỉ dialog giải thích, chưa nối OAuth

### Home
- ✅ Điểm, streak, 3 nhiệm vụ, gợi ý: `app/04`, `app/05`, `server/04`
- ✅ Tìm kiếm: `app/29`
- ✅ Xem sau / danh sách phát shortcuts: `app/04`
- ✅ Reading card / floating video: `app/20`–`app/23`, `server/06`

### Video
- ✅ Catalog, filter, card: `app/06`, `server/05`
- ✅ Player thật + floating + music dock: `server/05`, `app/20`–`app/23`
- ✅ Audio-only / record mode: `app/32`
- ✅ Split video + game: `app/34`, `app/35`
- 🟡 Quality/speed/volume menu, watchlist, continue, channel, share, download, extract MP3, quiz: code + unit/instrumented tests; một số nút có trong `app/14`, `app/18`, `app/30`
- 🟡 Video quiz cuối bài: code/test, không có ảnh riêng

### Music
- ✅ Thư viện + filter: `app/07`, `server/13`
- ✅ Now Playing + lyrics + floating video: `app/08`, `server/06`
- ✅ Hàng đợi + kéo đổi thứ tự: `app/33`
- ✅ Row menu/detail: `app/30`, `app/31`
- 🟡 Nhạc nền notification/lock screen, audio focus, search, favorite, download, playlist: code + service/unit tests; ảnh notification `app/17`
- 🟡 TTS/MP3 extraction: code + test

### News
- ✅ Feed + filter + search: `app/09`, `server/07`, `app/29`
- ✅ Article reader + A−/A+ + actions: `app/13`, `app/14`, `server/08`
- ✅ Quiz từ bài báo (server thật): `server/09`
- ✅ Tin liên quan: `server/10`
- ✅ Reading card khi rời tab: `app/19`, `server/10`
- ✅ Khôi phục vị trí đọc sau process death: code + `ReadingPositionCodecTest`
- ✅ Bookmark/download/TTS/add playlist: action row `app/14`; code/test

### Games
- ✅ Hub + thử thách + 2048 + Tic-Tac-Toe: `app/10`, `app/24`–`app/28`, `server/11`
- ✅ Split game + video / snake notice: `app/34`, `app/35`
- 🟡 Snake, Beat Tiles, Guess Song, Knowledge Quiz, leaderboard, badges, SFX: code/UI + unit tests; hub hiển thị các game, nhưng bộ ảnh hiện tại không có màn chơi riêng cho từng game
- 🟡 Daily challenge/badges/wrapped: code; ảnh wrapped `app/19`

### Account
- ✅ Hồ sơ, điểm, streak, pet: `app/11`, `app/12`, `server/12`
- ✅ Shop card / downloads / playlists / wrapped: `app/12`, `app/18`, `app/19`
- 🟡 Avatar + frame, badges, leaderboard, shop screen chi tiết: code; không có ảnh riêng trong bộ hiện tại

### Settings
- ✅ Settings + data saver + reminders + audio conflict + game sound: `app/15`, `app/16`
- ✅ Language VI/EN ngay lập tức: `app/36`–`app/45`
- ✅ Theme light: toàn bộ ảnh `app/` là light
- 🟡 Theme dark: code có, nhưng lần chạy screenshot này chỉ generate light (không đủ RAM chạy thêm dark)
- 🟡 Mô phỏng mất mạng: toggle trong settings; code + test, không có ảnh riêng
- ✅ Notifications/reminders: `app/17`

### Offline / sync / backend
- ✅ Downloads/offline files: `app/18`
- ✅ Room cache + offline-first: code/test
- ✅ Sync outbox event/mission/progress/playlist, 409 merge: code + `core:sync` test; server log thật có `/me/events`, `/me/missions/today`, `/me/progress`, `/me/playlists`
- ✅ Point spend ledger (+50, -30 idempotent, overdraft 400): backend test + live curl
- ✅ 9 bảng backend, 18 endpoint, seed 50×3, media `/media`: backend test + live server
- ✅ Media local 50 video + 50 audio, ffprobe H.264/AAC/MP3, HTTP 200
- ✅ APK latest: server + offline, `USE_FAKE_BACKEND` đúng, có `reading_positions` + `spend:`, ký v2

## Kết quả tự động đã chạy

- `./gradlew -p backend test` — **BUILD SUCCESSFUL**
- `:core:datastore:testDebugUnitTest`, `:core:session:testDebugUnitTest`, `:data:auth:testDebugUnitTest` — pass
- `:feature:news:compileDebugKotlin` — pass
- `:app:testDebugUnitTest` với các `*ScreenshotTest*` — **BUILD SUCCESSFUL**, sinh 46 ảnh light
- Release server/offline APK — **BUILD SUCCESSFUL**
- Live backend: login → catalog → `/media/video/v1.mp4` 200 → events/missions/progress/playlists; spend ledger +50/-30/overdraft

## Còn hạn chế

- ⛔ PostgreSQL thật: chưa chạy vì Docker daemon tắt + RAM thấp; H2 đã test.
- ⛔ Emulator live lần cuối không ổn định vì RAM host; ảnh `app/` được render bằng Robolectric, còn `server/` là phiên emulator thật trước đó.
- 🟡 Dark theme, một số game (Snake/Beat Tiles/Guess Song/quiz), shop, leaderboard, badges chưa có ảnh riêng trong bộ này — code/UI có, nhưng không chụp được hết.
- Chưa có SMS/email OTP thật, CDN/transcode, Google login, thumbnail/Coil, RSS; shop/pet inventory vẫn local (điểm tiêu đã sync).
- Report PDF không bị đụng.

## Cách mở

- Gallery: mở `demo-shots/index.html` bằng trình duyệt.
- Từng ảnh: `demo-shots/app/` và `demo-shots/server/`.
- Nén để gửi: `demo-shots.zip` (nếu có).
