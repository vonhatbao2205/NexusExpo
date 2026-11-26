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

| Phụ trách trong đợt v2 | Sản phẩm có thể đối chiếu |
|---|---|
| Claude Code · tích hợp | Thiết kế lại thành phần Compose và các màn hình khách dùng, ghép thanh điều hướng thích ứng và chuyển cảnh dùng chung thẻ. Viết shader cho cực quang và vé QR, nối bộ sinh GLB với màn hình 3D. [Chủ đề](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme) · [Màn hình](../app/src/main/java/com/nexus/expo/feature) · [Chuyển cảnh](../app/src/main/java/com/nexus/expo/ui/SharedTransitions.kt) · [Bộ sinh GLB](../tools/venue3d/build_glb.py) |
| Claude Code · bản đồ | Bố trí lại mặt bằng và các sân quanh vòng Ring, sửa lớp vẽ và bảng kéo. Sau khi đổi tầng, cử chỉ kéo và chụm nay điều khiển đúng camera. [Brief](agents/TASK_MAP_REDESIGN.md) · [Kết quả trên emulator](agents/REPORT_map.md) · [Mặt bằng](../tools/venuegen/generate.py) · [Các lớp vẽ](../app/src/main/java/com/nexus/expo/feature/map/render/MapDrawing.kt) · [Cử chỉ](../app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) · [Bảng kéo](../app/src/main/java/com/nexus/expo/feature/map/sheet/MapSheetContent.kt) |
| Codex · dữ liệu và Supabase | Nâng Room lên v2. Khi đồng bộ, kiểm tra chủ bộ nhớ đệm và phiên bản thay đổi trước khi xóa mục đã gửi. Viết migration thu hồi quyền gọi hàm quản trị và khóa theo tài khoản khi kiểm tra giới hạn đặt phòng. Claude Code áp dụng migration này lên dự án demo qua Supabase MCP sau khi sinh viên đồng ý, rồi kiểm tra lại quyền gọi hàm, các index và trigger đặt phòng. [Brief](agents/TASK_BACKEND_HARDENING.md) · [Room](../core/data/src/main/kotlin/com/nexus/expo/data/NexusDatabase.kt) · [Đồng bộ](../core/data/src/main/kotlin/com/nexus/expo/data/SyncWorker.kt) · [Migration](../supabase/migrations/20261126120000_hardening.sql) |
| Codex · hiệu năng và bản release | Kiểm tra các lớp còn lại sau R8, đo bộ định tuyến Kotlin trước và sau khi đổi hàng đợi ưu tiên. Thêm JankStats, module sinh Baseline Profile, Macrobenchmark và bộ ảnh Roborazzi đầu tiên. [Brief hiệu năng](agents/TASK_PERF_RELEASE.md) · [Kết quả trên JVM và R8](perf/FINDINGS.md) · [Brief đo trên thiết bị](agents/TASK_BENCH_RUN.md) · [Quy trình đo](perf/BENCHMARKS.md) |
| Codex · khởi động | Dời khởi tạo Supabase sang lần đầu cần client. Thêm đường thử lại khi đọc trạng thái cục bộ thất bại và test chọn màn hình sau khi thử lại. [Brief](agents/TASK_STARTUP_DATA.md) · [Báo cáo](agents/REPORT_startup.md) |
| Codex · kiểm thử màn hình | Mở rộng bộ ảnh chuẩn thành 10 ảnh thành phần và 10 ảnh màn hình, gồm lịch tiếng Việt ở cả hai chủ đề. Thêm test đếm phiên và xóa bộ lọc trong lịch. [Brief](agents/TASK_SCREEN_TESTS.md) · [Ảnh và cách kiểm tra](perf/SCREENSHOTS.md) · [Kết quả và điều kiện chạy](agents/REPORT_tests.md) |
| Codex · tài liệu v2 | Đối chiếu README và sơ đồ kiến trúc với mã, cập nhật nhật ký phân công và kiểm tra liên kết. [Brief](agents/TASK_DOCS_V2.md) · [Báo cáo](agents/REPORT_docs.md) |

## Các lựa chọn từ bản đánh giá công nghệ

Dự án dùng Haze 2.1 cho kính mờ, AGSL cho nền cực quang và hiệu ứng trên vé, chuyển cảnh Compose cho hai màn hình có chung thẻ. Mô hình do Blender xuất sang GLB được nạp bằng SceneView và Filament. [Bản đánh giá công nghệ](../Đánh%20giá%20công%20nghệ%20Nexus.pdf) · [Hệ thống giao diện](ARCHITECTURE.md#hệ-thống-giao-diện) · [Mô hình 3D](ARCHITECTURE.md#mô-hình-3d-từ-mặt-bằng)

Dự án chưa có công cụ biên soạn tệp hoạt ảnh `.riv` cho Rive hay `.json` cho Lottie. Dấu xác nhận giữ chỗ được vẽ trực tiếp bằng Compose trong `SuccessBurst`, còn hiệu ứng ánh sáng dùng AGSL. [Quyết định v2](agents/TASK_DOCS_V2.md) · [Dấu xác nhận](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/component/Celebrate.kt) · [Shader](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Shaders.kt)

Dự án giữ kiểu biểu tượng Material Symbols Rounded cho tab đang chọn và nét viền cho tab thường. Trong mã Compose, hai biến thể tương ứng là `Icons.Rounded` và `Icons.Outlined`. Vì vậy giao diện không thêm Lucide. Logo đơn vị triển lãm nằm sẵn trong APK và được `LogoStore` giải mã theo kích thước cần dùng. Dự án chưa dùng Coil vì không tải ảnh từ mạng. [Quyết định v2](agents/TASK_DOCS_V2.md) · [Biểu tượng tab](../app/src/main/java/com/nexus/expo/feature/main/MainShell.kt) · [LogoStore](../app/src/main/java/com/nexus/expo/core/LogoStore.kt)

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

| Vấn đề trong đợt v2 | Cách xử lý |
|---|---|
| Codex chạm hạn mức sử dụng giữa chừng | Công việc bị ngắt và được tiếp tục ở lượt sau. Brief và báo cáo theo từng phần ghi lại phạm vi và kết quả để đối chiếu khi bàn giao. [Ghi nhận đợt v2](agents/TASK_DOCS_V2.md) · [Báo cáo khởi động](agents/REPORT_startup.md) |
| Hai agent build cùng lúc trong một checkout | Cache KSP bị hỏng và bước tạo dex có lần thất bại. Chạy lại sau khi lượt build kia kết thúc đã xử lý được các lỗi này. [Ghi nhận đợt v2](agents/TASK_DOCS_V2.md) · [Quy tắc dùng chung Gradle](agents/AGENT_RULES.md) |
| Hai agent dùng chung emulator | Cài bản mới có thể thay bản mà agent kia đang chụp. Agent bản đồ chụp ngay sau khi cài bản của mình, còn lượt đo benchmark được dành riêng emulator đang chạy. [Brief bản đồ](agents/TASK_MAP_REDESIGN.md) · [Brief benchmark](agents/TASK_BENCH_RUN.md) |
| JSON có giá trị dịch vụ `CLOAKROOM` mà enum cũ chưa có | Giá trị của quầy gửi đồ trong bộ sinh phải khớp với `ServiceType` để Kotlin giải mã được địa điểm. Enum hiện có `CLOAKROOM`. [Quầy gửi đồ trong bộ sinh](../tools/venuegen/generate.py) · [ServiceType](../core/model/src/main/kotlin/com/nexus/expo/model/venue/Venue.kt) |

## Kiểm tra đã chạy

- Mặt bằng v2 có 213 đối tượng trên L1 và 65 trên L2. Bài test trọng tâm kiểm tra 4.170 lượt chạm trên hai tầng. [Dữ liệu trong APK](../app/src/main/assets/venue/nexus_expo_2026.json) · [Test trọng tâm](../core/map-engine/src/test/kotlin/com/nexus/expo/mapengine/VenueCentroidTest.kt)
- Ở đợt đầu, `python3 -I tools/venuegen/content/validate.py` đạt với 285 đơn vị, 177 phiên (37 phiên tiếng Việt), 110 diễn giả, 16 phòng. Đợt đó đã chạy 9 test dữ liệu, 14 test engine, 10 test routing Kotlin, 16 test `:core:data`, 11 test ViewModel, 9 test Rust và clippy với `-D warnings`. [Kiểm tra nội dung](../tools/venuegen/content/validate.py) · [Quy trình CI](../.github/workflows/android.yml)
- Trong đợt v2, lượt kiểm tra khởi động ghi nhận 41 test `:core:data` và 24 test `:app` đạt. Lượt kiểm tra giao diện sau đó ghi nhận 34 test đạt khi dùng các lớp ứng dụng đã biên dịch, gồm cả 20 ảnh chuẩn. [Báo cáo khởi động](agents/REPORT_startup.md) · [Báo cáo kiểm thử màn hình](agents/REPORT_tests.md)
- Sau khi ghép bản đồ v2, agent bản đồ chạy lại các bộ test và ghi nhận 9/9 test model, 16/16 test engine, 14/14 test routing, 41/41 test dữ liệu và 27/27 test ứng dụng đạt. [Kết quả tích hợp](agents/REPORT_map.md)
- Chạy thử trên emulator Pixel 7 API 36: onboarding, đăng nhập tài khoản demo, đăng ký phiên KEY-21 qua Supabase (số ghế trong database tăng từ 1119 lên 1120 và mục lịch trình xuất hiện trong bảng `plan_items`), chọn và bỏ chọn gian, nhấn giữ để thêm vào lịch trình, vẽ tuyến, xoay ngang giữ nguyên lựa chọn và lịch trình, màn hình 3D với GPU thật.

## Kiểm tra và chỉnh sửa của sinh viên

- Thiết bị, phiên bản Android và bản build đã dùng:
- Một thao tác đã tự thử trên bản đồ, kết quả mong đợi và kết quả quan sát:
- Một ca đăng ký hoặc đặt phòng đã đối chiếu giữa ứng dụng và dữ liệu:
- Nội dung do AI tạo đã sửa, lý do và cách kiểm tra lại:
- Đường dẫn video trình diễn và các mốc thời gian:
