# NEXUS EXPO 2026

Bài giữa kỳ môn Phát triển phần mềm cho thiết bị di động, đề tài số 4 "Sơ đồ phòng hội nghị/triển lãm". Ứng dụng Android giúp khách tìm gian hàng, xem phiên nào đang diễn ra, lên lịch tham quan và đặt phòng họp tại một triển lãm công nghệ giả lập ở TP.HCM, diễn ra từ 10 đến 12 tháng 12 năm 2026.

Bản đồ có 275 đối tượng tương tác chia trên hai tầng, mỗi tầng vẽ trên một Canvas riêng và đều nằm trong giới hạn 50 đến 250 đối tượng của đề. Số liệu dưới đây lấy từ mảng `objects` theo `levelId` và `kind`. Cây, hành lang và chi tiết kiến trúc nằm trong mảng `decor` và không tính là đối tượng. [Dữ liệu đóng gói trong APK](app/src/main/assets/venue/nexus_expo_2026.json)

| Tầng | Gian hàng | Pavilion | Hội trường | Sân khấu | Phòng họp | Dịch vụ | Tổng |
|---|---:|---:|---:|---:|---:|---:|---:|
| L1 · Expo Floor | 165 | 15 | 1 | 6 | 0 | 24 | 211 |
| L2 · Summit Level | 36 | 0 | 5 | 0 | 12 | 11 | 64 |

Nexus Ring lấy cảm hứng từ vòng đi bộ của Expo 2025 Osaka. Sáu khu quanh vòng có hình khối riêng. Space Frontier dùng các pavilion đứng riêng như Paris Air Show, Robotics Works xếp gian theo lưới như Hannover Messe, Game Arena đặt sân khấu giữa khu như Tokyo Game Show. Digital Arts Gallery có mái vòm trình chiếu theo Ars Electronica, Future Mobility có đường chạy thử theo IAA Mobility và Green Future có sân vườn theo Expo 2020 Dubai. Trên L2, Summit Level tách hội nghị khỏi sàn triển lãm theo Web Summit, còn Launchpad Skybridges đặt các gian startup cạnh nhau theo Eureka Park của CES. Mỗi khu ghi nguồn cảm hứng và ý tưởng đã mượn trong `ZONE_META`. [Bộ sinh địa điểm](tools/venuegen/generate.py)

## Thử một lượt tham quan

- Tìm gian: mở bản đồ, đổi tầng hoặc chuyển giữa mặt bằng 2D và mô hình nghiêng 2.5D. Tìm theo mã gian, tên đơn vị, sản phẩm hoặc tên phiên trong ngày, và kết hợp bộ lọc khu, loại, trạng thái. Màu khu giúp định hướng; viền vàng, vạch chéo và nét đứt lần lượt chỉ sắp đầy, hết chỗ và tạm đóng. [Màn hình bản đồ](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [Chú giải chi tiết](docs/ARCHITECTURE.md#chú-giải-trạng-thái)
- Lập lịch trình: chạm một gian để mở chi tiết, nhấn giữ để thêm hoặc bỏ điểm dừng. Bảng kéo dưới bản đồ có ba thẻ Khám phá, Chi tiết và Lịch trình. Thẻ Lịch trình hiện đường đi bộ theo tầng, thời gian đến dự kiến và cảnh báo trùng phiên. Nút "Tối ưu thứ tự" gọi lõi Rust với `optimizeOrder = true`: các phiên giữ đúng giờ, còn gian hàng được chèn vào khoảng trống sao cho tổng quãng đi ngắn nhất. [PlanTab](app/src/main/java/com/nexus/expo/feature/map/sheet/PlanTab.kt) · [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [Thuật toán Rust](rust/nexus-core/src/itinerary.rs)
- Giữ chỗ: chọn phiên để đăng ký hoặc vào danh sách chờ, chọn phòng họp để xem và đặt khung giờ. Ở chế độ khách, mọi thứ lưu trên máy và việc giữ chỗ được mô phỏng. Với tài khoản Supabase, máy chủ quyết định còn chỗ hay phải chờ. Có thể bật nhắc trước phiên đã đăng ký 5, 10, 15 hoặc 30 phút và mở thẻ QR vào cổng trong hồ sơ. [Đăng ký và đặt phòng](core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt) · [Bộ lập lịch nhắc](core/data/src/main/kotlin/com/nexus/expo/data/SessionReminderScheduler.kt) · [Thẻ QR và cài đặt](app/src/main/java/com/nexus/expo/feature/profile/BadgeAndSettings.kt)
- Đổi góc nhìn: nút 3D mở mô hình Filament có thể xoay quanh và tách hai tầng. Engine Filament chỉ được tạo khi màn hình 3D mở. Ứng dụng có chủ đề sáng, tối hoặc theo hệ thống, và bản đồ chuyển sang bảng màu đêm từ 18 giờ 30 theo đồng hồ triển lãm. Ngoài ngày sự kiện, kéo thanh giờ mô phỏng để xem trạng thái gian và sân khấu thay đổi. [Mô hình 3D](feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt) · [Chủ đề ứng dụng](app/src/main/java/com/nexus/expo/navigation/NexusApp.kt) · [Đồng hồ triển lãm](app/src/main/java/com/nexus/expo/core/ExpoClock.kt)
- Ngôn ngữ: giao diện có tiếng Anh (`en-US`, mặc định) và tiếng Việt. Từ Android 13, mục Ngôn ngữ trong cài đặt ứng dụng mở bộ chọn ngôn ngữ của hệ thống. Tên gian và nội dung triển lãm đến từ JSON nên giữ nguyên. [Bản dịch tiếng Việt](app/src/main/res/values-vi/strings.xml) · [Cấu hình locale](app/build.gradle.kts)

Khi xoay ngang, thanh điều hướng chuyển thành rail bên trái và bảng kéo thu gọn còn một dòng để bản đồ có đủ chiều cao.

## Chạy ứng dụng

### Android Studio

Mở thư mục chứa `settings.gradle.kts`, chọn Gradle JDK 21, cài Android SDK Platform 37.0 và Build Tools 37.0.0 trong SDK Manager, rồi Sync Project. Chọn cấu hình `app` và Run trên thiết bị API 26 trở lên, ABI `arm64-v8a` hoặc `x86_64`. Dự án dùng Gradle Wrapper 9.9.2, AGP 9.5.2 với Kotlin tích hợp, `compileSdk = 37` và `targetSdk = 36`. [Cấu hình app](app/build.gradle.kts) · [Phiên bản plugin](gradle/libs.versions.toml) · [Gradle Wrapper](gradle/wrapper/gradle-wrapper.properties) · [SDK dùng trong CI](.github/workflows/android.yml)

Màn hình 3D cần GPU thật. Trên emulator, chọn Graphics là Hardware (hoặc chạy `emulator -gpu host`); với renderer phần mềm SwiftShader, Filament chỉ vẽ ra nền trắng.

### NixOS hoặc Linux x86_64

Từ thư mục gốc, vào dev shell của flake (JDK 21, Android SDK, NDK, emulator, rustup). Lệnh thứ hai tạo `app/build/outputs/apk/debug/app-debug.apk`, lệnh thứ ba cài lên thiết bị hoặc AVD đang chạy. Các bài kiểm thử ở dòng cuối chạy trên JVM, không cần máy ảo. [Flake](flake.nix) · [Quy trình build](.github/workflows/android.yml)

```sh
nix develop
./gradlew :app:assembleDebug
./gradlew :app:installDebug
./gradlew :core:model:test :core:map-engine:test :core:routing:testDebugUnitTest :core:data:testDebugUnitTest :app:testDebugUnitTest
```

### Tài khoản và Supabase

Bản build đã kèm URL và khóa publishable của dự án Supabase dùng cho bài này. Có thể đăng nhập ngay bằng tài khoản demo đã xác nhận email:

```text
Email:    demo@nexusexpo.app
Mật khẩu: NexusDemo2026!
```

Nút "Continue as guest" cho phép dùng toàn bộ ứng dụng mà không cần mạng. Để tự tạo tài khoản mới trên dự án này, chủ dự án cần vào Supabase Dashboard, mục Authentication: tắt "Confirm email" (hoặc cấu hình SMTP riêng, vì SMTP mặc định chỉ gửi thư cho thành viên team) và thêm `nexusexpo://auth/callback` vào danh sách Redirect URLs để liên kết xác nhận mở thẳng ứng dụng.

Để dùng dự án Supabase khác, áp dụng hai migration theo thứ tự, nạp seed, rồi thêm hai dòng dưới vào `local.properties` ở thư mục gốc và build lại. Shell hook của `nix develop` ghi lại tệp này với `sdk.dir`, nên hãy thêm hai dòng sau khi đã vào shell. [Đọc cấu hình](app/build.gradle.kts) · [Shell hook](flake.nix) · [Migration](supabase/migrations) · [Seed](supabase/seed/seed.sql)

```properties
supabase.url=https://<project-ref>.supabase.co
supabase.key=<publishable-key>
```

### Sinh lại dữ liệu hoặc thư viện native

Bộ sinh Python đọc danh mục nội dung, dựng hình học hai tầng, nối lối vào với đồ thị đi bộ và ghi lại asset JSON. Script Rust dùng NDK build `libnexus_core.so` cho hai ABI rồi sinh lại bindings bằng UniFFI. Hai tệp `.so` và bindings Kotlin đã được commit, nên build APK không cần cài Rust. [Bộ sinh JSON](tools/venuegen/generate.py) · [Script build Rust](scripts/build-rust.sh) · [Thư viện native](core/routing/src/main/jniLibs) · [Bindings Kotlin](core/routing/src/main/java/uniffi/nexus_core/nexus_core.kt)

```sh
python3 -I tools/venuegen/generate.py
python3 -I tools/supabase/make_seed.py
scripts/build-rust.sh
```

## Kiến trúc mã nguồn

Mũi tên chỉ từ module dùng sang module được tham chiếu. `:core:model` chứa model và hợp đồng chung. `:core:model` và `:core:map-engine` là module JVM thuần, nên phần hình học được kiểm thử trực tiếp trên dữ liệu thật của APK mà không cần Android. [Danh sách module](settings.gradle.kts) · [Phụ thuộc của app](app/build.gradle.kts) · [Data](core/data/build.gradle.kts) · [Routing](core/routing/build.gradle.kts) · [Map engine](core/map-engine/build.gradle.kts) · [3D](feature/venue3d/build.gradle.kts)

```mermaid
flowchart LR
    A[":app"] --> M[":core:model"]
    A --> E[":core:map-engine"]
    A --> D[":core:data"]
    A --> R[":core:routing"]
    A --> S[":core:designsystem"]
    A --> V[":feature:venue3d"]
    E --> M
    D --> M
    D --> R
    R --> M
    V --> M
    V --> S
```

| Lớp | Package và trách nhiệm |
|---|---|
| Dữ liệu | `com.nexus.expo.model` định nghĩa địa điểm, người dùng và hợp đồng repository. `com.nexus.expo.data` đọc asset, quản lý Room, DataStore và kết nối Supabase. [Hợp đồng](core/model/src/main/kotlin/com/nexus/expo/model/repository/Repositories.kt) · [Nguồn địa điểm và tùy chọn](core/data/src/main/kotlin/com/nexus/expo/data/VenueAndSettings.kt) |
| Trạng thái | `com.nexus.expo.feature.map` nhận thao tác và phát `MapUiState`. Hilt cấp repository và `RouteEngine` từ `DataModule`, còn `AppModule` cấp cấu hình Supabase từ `BuildConfig`. [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [DataModule](core/data/src/main/kotlin/com/nexus/expo/data/DataModule.kt) · [AppModule](app/src/main/java/com/nexus/expo/di/AppModule.kt) |
| Hiển thị | `com.nexus.expo.mapengine` tính hình học và đối tượng trúng chạm. `com.nexus.expo.feature.map.render` vẽ bằng Compose Canvas. `com.nexus.expo.venue3d` dựng cảnh Filament từ cùng dữ liệu địa điểm. [Engine](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine) · [Canvas](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) · [Cảnh 3D](feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt) |

## Tổ chức dữ liệu

- Địa điểm đóng gói: `Venue` chứa ngày sự kiện, tầng, khu, đối tượng, đơn vị triển lãm, phiên, diễn giả, trang trí, đồ thị `nav` và các khung phòng bận mẫu. Mỗi `VenueObject` có `id` ổn định, `levelId`, `zoneId`, đa giác `footprint` và chiều cao theo mét; `entrance` và `navNodeId` nối gian với lối đi. Phiên trỏ tới phòng qua `objectId` và dùng `day` cùng số phút tính từ nửa đêm. Bộ sinh dùng seed cố định nên chạy lại cho đúng cùng một tệp. [Schema Kotlin](core/model/src/main/kotlin/com/nexus/expo/model/venue/Venue.kt) · [Bộ sinh](tools/venuegen/generate.py) · [Danh mục đầu vào](tools/venuegen/content)
- Logo đơn vị trưng bày: 216 biểu tượng WebP 192 px trong `assets/logos`, do Codex sinh bằng công cụ tạo ảnh theo từng lưới 4×4 rồi cắt ra. `LogoStore` giải mã ngoài main thread, giảm còn 96 px để vẽ lên nóc gian ở mức zoom chi tiết. [LogoStore](app/src/main/java/com/nexus/expo/core/LogoStore.kt) · [Công cụ cắt logo](tools/logos)
- Trên thiết bị: Room v1 có sáu bảng. `LocalAccount` nhận diện chủ bộ nhớ đệm, `SavedPlan` lưu thứ tự điểm dừng, `Favorite` lưu yêu thích, `Seat` lưu đăng ký, `Booking` lưu lịch phòng, `Pending` là hàng đợi bền vững (outbox) cho các thay đổi lịch trình và yêu thích chưa gửi lên máy chủ. Tùy chọn giao diện và nhắc lịch dùng DataStore. [NexusDatabase](core/data/src/main/kotlin/com/nexus/expo/data/NexusDatabase.kt) · [DataStore](core/data/src/main/kotlin/com/nexus/expo/data/VenueAndSettings.kt)
- Trên Supabase: RLS cho phép ai cũng đọc được số chỗ trong `sessions` và giờ phòng bận trong `room_busy_slots`; `profiles`, `registrations`, `plan_items`, `favorites` và `room_bookings` chỉ chủ tài khoản đọc ghi được. Khi đăng ký, trigger khóa hàng của phiên rồi cấp ghế hoặc xếp vào danh sách chờ. Khi hủy một ghế đã xác nhận, người chờ lâu nhất được đôn lên. Trigger đặt phòng ghi khoảng `[bắt đầu, kết thúc)` vào `room_busy_slots`, và ràng buộc loại trừ GiST trên `(room_id, during)` chặn hai khoảng giao nhau của cùng phòng kể cả khi hai yêu cầu tới cùng lúc. [Phiên, tài khoản và RLS](supabase/migrations/20261125120000_nexus_core_schema.sql) · [Đặt phòng](supabase/migrations/20261125123000_room_bookings.sql)

## Từ tọa độ địa điểm đến điểm chạm

Trong hệ world, `x` hướng đông, `y` hướng nam và `z` hướng lên, đơn vị mét. Gọi `p = (px, py)` là tâm xoay, `φ` là góc xoay mặt bằng, `θ` là góc nghiêng và `h` là `heightScale`. Ở chế độ 2D cả hai góc bằng 0; khi chuyển xong sang 2.5D, `φ = -14°` và `θ = 52°`. Phép chiếu và phép đảo trên mặt sàn (`z = 0`): [Projection.kt](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Projection.kt)

```text
dx = x − px                         dy = y − py
xr = dx·cosφ − dy·sinφ              yr = dx·sinφ + dy·cosφ
u  = px + xr                        v  = py + yr·cosθ − z·sinθ·h

Từ (u, v) về sàn:
a = u − px                          b = (v − py) / cosθ
x = px + a·cosφ + b·sinφ            y = py − a·sinφ + b·cosφ
```

Camera đổi tọa độ scene `q = (u, v)` sang pixel bằng `screen = q·s + o`, với tỉ lệ `s` và độ dời `o`; phép đảo là `q = (screen − o)/s`. Để zoom quanh tâm hai ngón tay `F`, đặt `s′ = clamp(s·factor, min, max)` và `o′ = F − (F − o)·s′/s`, nhờ vậy điểm scene dưới hai ngón tay đứng yên. Sau mỗi thay đổi, clamp giữ `(C − o)/s` trong khung bao của cảnh, với `C` là tâm phần màn hình không bị thanh tìm kiếm và bảng kéo che. Hệ quả là tâm vùng nhìn thấy luôn nằm trên bản đồ, nên không thể kéo bản đồ ra hẳn khỏi màn hình. [Camera.kt](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) · [MapCameraController](app/src/main/java/com/nexus/expo/feature/map/render/MapCameraController.kt)

Hit-testing dùng đúng hình đang vẽ. `HitTester` đảo camera, đổi dung sai 14 dp sang đơn vị scene rồi lấy ứng viên quanh điểm chạm từ `SpatialGrid`. Với mỗi ứng viên hợp lệ, phép thử chẵn lẻ đếm số lần tia cắt cạnh của mặt trên, các mặt bên đang nhìn thấy và phần chỏm vòm. Nếu nhiều hình cùng chứa điểm, đối tượng có `depth` lớn nhất (gần người xem nhất) thắng. Nếu chạm hụt ra ngoài, engine chọn đối tượng có cạnh gần nhất trong dung sai. Khi đang lọc, chạm ngắn chỉ nhận đối tượng khớp lọc hoặc đối tượng đang chọn, nhấn giữ chỉ nhận đối tượng khớp lọc. [HitTester](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt) · [SpatialGrid](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/SpatialGrid.kt) · [Xử lý cử chỉ](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

Bài kiểm thử chạm 4.125 lần vào trọng tâm mặt trên: 275 đối tượng, 3 mức nghiêng, 5 camera khác nhau. Ở 2D, mỗi lần chạm phải trả về đúng đối tượng; khi nghiêng, chỉ chấp nhận đối tượng khác nếu nó nằm phía trước và hình chiếu của nó thật sự chứa điểm chạm. [VenueCentroidTest](core/map-engine/src/test/kotlin/com/nexus/expo/mapengine/VenueCentroidTest.kt)

## Trạng thái và hiệu năng

`MapViewModel` là nguồn trạng thái chung của canvas, bộ lọc và bảng kéo. Chạm một gian đặt `selectedId` và mở thẻ Chi tiết; chạm lại hoặc chạm nền thì bỏ chọn, các gian khác không đổi trạng thái. Chọn một dòng trong bảng kéo sẽ đổi tầng nếu cần và đưa camera tới gian đó. Lịch trình là danh sách chọn nhiều, độc lập với `selectedId`: xóa một dòng trong bảng kéo thì số thứ tự trên bản đồ cập nhật ngay. Khi đổi bộ lọc, gian đang chọn vẫn được giữ và bảng kéo ghi "Not in filter" nếu nó nằm ngoài kết quả. Reset View chỉ đưa camera về khung nhìn toàn tầng, không đụng tới bộ lọc hay lịch trình. `MapSavedState` trong `SavedStateHandle` lưu đối tượng đang chọn, bộ lọc, tầng, chế độ nhìn, thẻ đang mở, việc hiện tuyến và camera (tâm world và dp/m) để khôi phục sau khi xoay máy. [MapState](app/src/main/java/com/nexus/expo/feature/map/MapState.kt) · [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [Bảng kéo](app/src/main/java/com/nexus/expo/feature/map/sheet/MapSheetContent.kt) · [Khôi phục camera](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)

Lịch trình và yêu thích ghi vào Room trước nên vẫn dùng được khi mất mạng. Với tài khoản đã đăng nhập, `SyncWorker` gửi các thay đổi trong outbox khi có kết nối rồi đối soát với máy chủ. Đăng ký phiên và đặt phòng thì cần máy chủ xác nhận. Khi ứng dụng ở tiền cảnh, Supabase Realtime đẩy thay đổi số ghế và khung phòng bận về máy. [Ghi cục bộ](core/data/src/main/kotlin/com/nexus/expo/data/SavedRepositories.kt) · [Đồng bộ](core/data/src/main/kotlin/com/nexus/expo/data/SyncWorker.kt) · [Realtime](core/data/src/main/kotlin/com/nexus/expo/data/LiveVenue.kt) · [Đặt chỗ](core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt)

Mỗi tầng chỉ dùng một Canvas. `ProjectedScene` tính sẵn các mặt khi tầng, phép chiếu, độ nâng hoặc chiều cao hiển thị thay đổi; khi kéo và zoom, hình học giữ nguyên và chỉ phép biến đổi camera đổi. `PathPool` tái dùng các đối tượng `Path`, `MapRenderModel` tính sẵn màu từng đối tượng, `MapLabels` đo chữ một lần cho cả tầng. Khi vẽ, một mảng cấp phát sẵn dùng để kiểm tra nhãn đè nhau, và lưới không gian thu hẹp số hình phải thử khi chạm. Việc lập tuyến chạy trên `Dispatchers.Default`, logo được giải mã trên `Dispatchers.IO`, còn engine 3D chỉ tồn tại trong màn hình 3D. [Chuỗi dựng hình và bảng mức chi tiết](docs/ARCHITECTURE.md) · [MapScreen](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)

Máy phát triển có 15 GB RAM dùng chung cho IDE, emulator và các agent, nên Gradle giới hạn heap 2 GB, Kotlin daemon 1.536 MB, tối đa 4 worker, dùng Serial GC và cho daemon nghỉ sau 15 phút không hoạt động. [gradle.properties](gradle.properties)

## Video và nhật ký AI

Video trình diễn: [[VIDEO_LINK]]

Claude Code (Anthropic) đóng vai agent chính và tích hợp; các agent OpenAI Codex CLI nhận những phần việc tách riêng theo brief trong `docs/agents`. Nhật ký ghi lại từng agent làm gì, lỗi đã phát hiện và cách kiểm tra, cùng phần dành cho sinh viên tự xác nhận. [Nhật ký sử dụng AI Agent](docs/AI_USAGE.md)
