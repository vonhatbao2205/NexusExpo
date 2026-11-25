# Nhật ký sử dụng AI Agent

Claude Code (Anthropic) là agent chính: phân tích đề, chọn kiến trúc, viết bản đồ, giao diện, phần tích hợp và chạy thử trên emulator. Các agent OpenAI Codex CLI (mô hình `gpt-6.2-astra`, mức suy luận cao, tối đa hai agent chạy cùng lúc) nhận những phần việc tách riêng, mỗi phần có một brief trong `docs/agents`. Claude Code còn dùng ba công cụ qua MCP: Mobbin để tham khảo mẫu giao diện, Supabase để tạo schema, nạp dữ liệu và tạo tài khoản demo, và các lệnh `adb` để chụp màn hình kiểm tra. [Quy tắc chung cho agent](agents/AGENT_RULES.md)

## Phân công và sản phẩm

| Phụ trách | Sản phẩm có thể đối chiếu |
|---|---|
| Claude Code · ứng dụng và tích hợp | Môi trường Nix, schema Supabase, bộ sinh mặt bằng hai tầng, model chung, hệ thống giao diện, engine hình học, bản đồ Compose với bảng kéo, các màn hình còn lại, màn hình 3D và phần ghép module. Commit `b4d467a`, `e96ffb7`, `4690daf`, `ac8ef6a`, `1f67b9a`, `7ea0f27`, `2272b21`. [Bộ sinh](../tools/venuegen/generate.py) · [Engine](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine) · [Màn hình bản đồ](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) |
| Codex · định tuyến | Lõi Rust (A*, sắp điểm dừng có ràng buộc giờ, phát hiện trùng lịch), script build NDK, bindings Kotlin qua UniFFI, hai thư viện `.so` và engine Kotlin dự phòng. Commit `3c2421c`. [Brief](agents/TASK_RUST_ROUTING.md) · [Mã Rust và test](../rust/nexus-core) · [Module routing](../core/routing/src) |
| Codex · nội dung và dữ liệu | Danh mục 285 đơn vị triển lãm, 177 phiên, 110 diễn giả, 16 phòng họp cùng script kiểm tra; module `:core:data` với Room, DataStore, tài khoản, đăng ký, đặt phòng, đồng bộ và nhắc lịch. Asset dùng 216 đơn vị cho các vị trí trên mặt bằng. Commit `1122d72`. [Brief](agents/TASK_CONTENT_AND_DATA.md) · [Danh mục](../tools/venuegen/content) · [Repository](../core/data/src/main/kotlin/com/nexus/expo/data) |
| Codex · kiểm thử engine, dữ liệu, seed và CI | Test camera, phép chiếu và hit-testing trên dữ liệu thật; test bất biến của bộ dữ liệu; script sinh seed SQL; workflow GitHub Actions. Commit `67e5c86`. [Brief](agents/TASK_ENGINE_TESTS_SEED_CI.md) · [Test engine](../core/map-engine/src/test) · [Test dữ liệu](../core/model/src/test/kotlin/com/nexus/expo/model/venue/VenueDatasetTest.kt) |
| Codex · bản địa hóa và test ViewModel | Bản dịch `values-vi` và 11 test JVM cho `MapViewModel`, `AgendaViewModel`. [Brief](agents/TASK_I18N_VM_TESTS.md) · [Bản dịch](../app/src/main/res/values-vi/strings.xml) · [MapViewModelTest](../app/src/test/java/com/nexus/expo/feature/map/MapViewModelTest.kt) |
| Codex · tài liệu | Bản nháp README, tài liệu kiến trúc và nhật ký này. Claude Code sau đó sửa lại nội dung theo mã hiện tại và theo hướng dẫn viết humanizer. [Brief](agents/TASK_DOCS.md) |
| Codex · logo | Logo dạng biểu tượng cho các đơn vị triển lãm, sinh bằng công cụ tạo ảnh của Codex theo từng lưới 4×4 rồi cắt thành WebP 192 px. [Brief](agents/TASK_LOGOS.md) · [Logo](../app/src/main/assets/logos) · [Công cụ cắt](../tools/logos) |

## Lỗi đã phát hiện và cách xử lý

| Vấn đề | Cách phát hiện và cách sửa |
|---|---|
| Chú thích của giới hạn kéo bản đồ ghi sai là "luôn thấy ít nhất một nửa" | Agent kiểm thử viết test kéo tới bốn góc và test thất bại. Bất biến đúng là tâm vùng nhìn thấy luôn nằm trên bản đồ; khi phóng to và kéo tới góc, bản đồ chỉ còn phủ một phần tư. Chú thích và test được sửa theo bất biến này. [Camera](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) · [CameraTest](../core/map-engine/src/test/kotlin/com/nexus/expo/mapengine/CameraTest.kt) |
| Compose BOM mới nhất đòi `compileSdk` 37.1, nixpkgs chỉ có 37.0 | Lỗi `checkDebugAarMetadata` khi build. Compose BOM được ghim ở `2026.09.00`, app dùng `compileSdk = 37`. [Version catalog](../gradle/libs.versions.toml) |
| Trùng binding Hilt khi ghép module dữ liệu | Trong lúc chờ `:core:data`, app dùng `InterimDataModule` với repository trong bộ nhớ để chạy thử bản đồ sớm. Khi module thật xong, Hilt báo trùng binding; module tạm được xóa và `AppModule` cấp `SupabaseConfig`. Bản cũ xem bằng `git show 7ea0f27:app/src/main/java/com/nexus/expo/di/InterimDataModule.kt`. |
| Thiếu RAM khi nhiều tiến trình chạy cùng lúc | RAM 15 GB đầy và swap kín khi có hai daemon Gradle lớn, một emulator do agent Rust tự mở và hai agent. Đã giảm heap Gradle xuống 2 GB, Kotlin daemon 1.536 MB, cho daemon tự tắt sau 15 phút, tắt emulator thừa và thêm luật cấm agent mở emulator. Một agent dữ liệu dừng giữa chừng trong lúc đó và được chạy lại. [gradle.properties](../gradle.properties) |
| Nút "Tối ưu thứ tự" không đổi gì | Agent tài liệu đọc mã và thấy bản đồ luôn gọi bộ định tuyến với `optimizeOrder = false`. `optimizePlan()` giờ tính một tuyến riêng với `optimizeOrder = true` rồi áp thứ tự mới; tuyến hiển thị và tùy chọn tránh cầu thang cũng lấy từ cài đặt người dùng. [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) |
| "Xem trên bản đồ" từ tab khác không chuyển tab và camera không bay tới | Phát hiện khi chạy thử trên emulator. MapViewModel tiêu thụ yêu cầu ngay nên tab shell không kịp thấy; hiệu ứng bay camera bị hủy vì key của `LaunchedEffect` đổi ngay khi yêu cầu được xóa. Đã thêm bộ đếm `revision` trong `MapFocusBus` và chạy animation trong coroutine scope của màn hình. [MapFocusBus](../app/src/main/java/com/nexus/expo/core/MapFocusBus.kt) · [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) |
| Màn hình 3D chỉ hiện nền trắng | Một cảnh thử chỉ có một khối lập phương cũng trắng, nên lỗi nằm ở renderer phần mềm SwiftShader của emulator. Chạy emulator với `-gpu host` thì Filament vẽ đúng. Mô hình được thu tỉ lệ 1 đơn vị = 10 m và đặt lại near/far cho camera. [Venue3DView](../feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt) |
| Bố cục ngang quá chật | Ảnh chụp khi xoay ngang cho thấy thanh tab và bảng kéo chiếm gần hết chiều cao. Đã chuyển sang thanh điều hướng dọc và rút header của bảng kéo còn một dòng. [MainShell](../app/src/main/java/com/nexus/expo/feature/main/MainShell.kt) |

## Kiểm tra đã chạy

- Đếm `objects` trong JSON theo `levelId`: 211 trên L1, 64 trên L2. `python3 -I tools/venuegen/content/validate.py` đạt với 285 đơn vị, 177 phiên (37 phiên tiếng Việt), 110 diễn giả, 16 phòng.
- Test JVM: 9 test dữ liệu, 14 test engine (gồm 4.125 lần chạm vào trọng tâm), 10 test routing Kotlin, 16 test `:core:data`, 11 test ViewModel; 9 test Rust và clippy với `-D warnings`.
- Chạy thử trên emulator Pixel 7 API 36: onboarding, đăng nhập tài khoản demo, đăng ký phiên KEY-21 qua Supabase (số ghế trong database tăng từ 1119 lên 1120 và mục lịch trình xuất hiện trong bảng `plan_items`), chọn và bỏ chọn gian, nhấn giữ để thêm vào lịch trình, vẽ tuyến, xoay ngang giữ nguyên lựa chọn và lịch trình, màn hình 3D với GPU thật.

## Kiểm tra và chỉnh sửa của sinh viên

- Thiết bị, phiên bản Android và bản build đã dùng:
- Một thao tác đã tự thử trên bản đồ, kết quả mong đợi và kết quả quan sát:
- Một ca đăng ký hoặc đặt phòng đã đối chiếu giữa ứng dụng và dữ liệu:
- Nội dung do AI tạo đã sửa, lý do và cách kiểm tra lại:
- Đường dẫn video trình diễn và các mốc thời gian:
