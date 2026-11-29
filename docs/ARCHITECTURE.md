# Kiến trúc bản đồ NEXUS EXPO

Mỗi gian giữ cùng một `VenueObject.id` từ lúc đọc JSON đến khi người dùng chạm bản đồ, mở bảng chi tiết hoặc thêm gian vào lịch trình. Trong một tầng, `SceneModel` ánh xạ ID sang chỉ số nguyên để engine truy cập nhanh các mảng hình học và màu. Khi tính đường đi, điểm đến là `navNodeId` gần lối vào của gian. [Schema địa điểm](../core/model/src/main/kotlin/com/nexus/expo/model/venue/Venue.kt) · [SceneModel](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/SceneModel.kt) · [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt)

## Từ mặt bằng đến khung hình

```mermaid
flowchart TD
    V["Venue và tầng đang xem"] --> M["SceneModel · đa giác theo mét"]
    U["MapUiState · lọc, chọn, giờ, tuyến"] --> R["MapRenderModel · màu và hệ số chiều cao"]
    M --> P["ProjectedScene · mặt trên, mặt bên, chỏm vòm"]
    R --> P
    T["Góc nghiêng, góc xoay và độ nâng"] --> P
    P --> G["SpatialGrid và đa giác nhận chạm"]
    P --> S["ScenePaths · dùng lại Path từ pool"]
    M --> L["MapLabels · bố cục chữ"]
    C["Camera · tỉ lệ và độ dời"] --> D["VenueCanvas"]
    R --> D
    S --> D
    L --> D
    C --> H["HitTester · pixel về scene"]
    G --> H
    H --> I["Chỉ số đối tượng rồi ID gửi về ViewModel"]
```

1. `SceneModel` chuẩn bị tọa độ của tầng dưới dạng `FloatArray`, phân nhóm mặt sàn, khối và nét trang trí. Mặt sàn xếp theo thứ tự: khu đất, sân ngoài trời, sàn nhà triển lãm, lối đi, rồi mới tới những gì nằm trong nhà (sân nội bộ, vườn, mặt nước, bồn cây). Cây trong vườn Green Future và bồn cây vẽ phẳng. Vành gỗ của vòng Ring là khối duy nhất không phải đối tượng, nổi ở cao độ 7 m và có bóng đổ trên mặt đất. Mọi tầng dùng chung một tâm xoay. Khi xem L2, các mảng nền L1 bên dưới làm mốc định hướng. `ProjectedScene` chiếu hình, tính khung bao, độ sâu và tập mặt trúng chạm cho từng đối tượng. Danh sách khối được sắp từ sau ra trước, lưới truy vấn dùng ô rộng 24 đơn vị scene. [SceneModel](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/SceneModel.kt) · [ProjectedScene](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/ProjectedScene.kt)
2. `rememberLevelFrame` giữ cảnh bằng `remember(model, tilt, render, lift)` và gói mọi thứ của một tầng (cảnh, `Path`, màu, chữ, logo, mũi tên lộ trình) vào một `LevelFrame`. Khi đổi tầng, `MapScreen` giữ `LevelFrame` của tầng cũ khoảng nửa giây để hai mặt sàn mờ dần vào nhau. Khi đổi góc nhìn hoặc khi gian được nâng lên, từng bước hoạt ảnh có hình học mới. Thay đổi `render`, chẳng hạn một tuyến mới, cũng có thể dựng lại cảnh. `ScenePaths` lấy `Path` cũ từ pool, gọi `rewind()` rồi nạp tọa độ mới. Camera nằm ngoài các khóa này. [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [ScenePaths và PathPool](../app/src/main/java/com/nexus/expo/feature/map/render/ScenePaths.kt)
3. `VenueCanvas` là một lời gọi `Canvas()` duy nhất, vừa vẽ vừa nhận cử chỉ. Trong khối vẽ, mỗi tầng giữ ba bản ghi `GraphicsLayer`: nền (trang trí, các đoạn tuyến, quầng sáng dưới đối tượng đang chọn, bóng và khối theo độ sâu), phát sáng (chỉ ban đêm khi có tuyến) và chữ (mũi tên chỉ hướng, ghim chọn, ghim lịch trình, tên khu, nhãn). Chấm LIVE và vòng định vị được vẽ thẳng mỗi khung có hoạt ảnh, các bản ghi khác chỉ được phát lại, nên hoạt ảnh không làm vẽ lại cả bản đồ. Khi đổi tầng, tầng mới vẽ đục, tầng cũ mờ dần phía trên từ texture nền và bản ghi chữ cuối cùng của nó. Nhãn, ghim và vòng chọn dùng tọa độ pixel sau biến đổi camera để vẫn đọc được khi thu nhỏ. Một lần pan/zoom chỉ đổi biến đổi của hình học đã chiếu, sau đó bố trí lại nhãn theo vùng nhìn và mức chi tiết. Màu mặt trên, màu mặt bên, độ mờ và thứ tự ghim có sẵn trong các mảng của `MapRenderModel`. [VenueCanvas](../app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) · [MapRenderModel](../app/src/main/java/com/nexus/expo/feature/map/render/MapRenderModel.kt)
4. Nhận chạm dùng cùng các mặt hiện trên màn hình, kể cả mặt bên và chỏm vòm. Đảo camera đưa pixel về scene. Grid lọc ứng viên theo khung bao rồi `HitTester` thử điểm trong đa giác theo quy tắc chẵn lẻ. Trong vùng chồng lấn, mặt thuộc đối tượng có độ sâu lớn nhất nhận chạm. Dung sai 14 dp chỉ quyết định theo khoảng cách tới cạnh khi không có hình nào chứa điểm. Phép đảo về sàn được dùng riêng để lưu tâm camera theo tọa độ world. [HitTester](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt) · [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [Công thức tọa độ](../README.md#từ-tọa-độ-địa-điểm-đến-điểm-chạm)

## Mô hình 3D từ mặt bằng

Blender đọc cùng tệp JSON với bản đồ. Script xuất mỗi đối tượng tương tác thành một nút mang tên `VenueObject.id` và gộp phần trang trí theo vật liệu trong từng tầng để giảm số lượt vẽ. Tệp GLB đi kèm APK, nên chỉ cần chạy Blender khi sinh lại mô hình. [Script Blender](../tools/venue3d/build_glb.py) · [Mô hình đóng gói](../app/src/main/assets/venue3d/nexus_venue.glb) · [Lệnh sinh lại](../README.md#sinh-lại-dữ-liệu-mô-hình-3d-hoặc-thư-viện-native)

Khi khách mở màn hình 3D, SceneView mới tạo engine Filament và nạp GLB. Cảnh dùng `RenderQuality.Default`, ánh sáng môi trường từ ảnh (IBL) và nguồn sáng mặt trời đổ bóng. Khi chọn gian, màn hình tìm nút theo ID và đổi màu vật liệu của riêng gian đó. Khi tách tầng, nút cha `LEVEL_2` nâng toàn bộ tầng trên. Nếu nạp GLB thất bại, màn hình dùng tọa độ trong `Venue` để dựng lại cảnh bằng các khối hình học cơ bản. [Màn hình 3D](../app/src/main/java/com/nexus/expo/feature/immersive/ImmersiveScreen.kt) · [Nạp cảnh, chọn gian và tách tầng](../feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt)

## Hệ thống giao diện

`NexusTheme` cấp màu theo vai trò cho cả Compose Material và các thành phần riêng. Nền sáng dùng xám lạnh với thẻ trắng, nền tối dùng các sắc xanh đen. Mức độ nổi của thẻ thể hiện bằng bóng trên nền sáng và viền mảnh trên nền tối. Space Grotesk dùng cho tiêu đề lớn và mã gian, Be Vietnam Pro dùng cho nội dung và nhãn. [Bảng màu](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Color.kt) · [Chủ đề và độ nổi](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Theme.kt) · [Kiểu chữ](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Type.kt)

Các nút và thẻ lọc lấy màu, kiểu chữ và hình dạng từ chủ đề. Màn hình ghép các thành phần này với dữ liệu từ ViewModel. Ví dụ, chi tiết phiên dùng `ListRow` cho giờ và phòng, hiển thị số ghế còn lại và vẽ dấu xác nhận `SuccessBurst` khi khách vừa được cấp ghế. [Nút](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/component/Buttons.kt) · [Thẻ lọc](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/component/Chips.kt) · [Hàng thông tin](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/component/Misc.kt) · [Hiệu ứng xác nhận](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/component/Celebrate.kt) · [Chi tiết phiên](../app/src/main/java/com/nexus/expo/feature/session/SessionDetail.kt)

`MainShell` giữ một `HazeState`, đánh dấu vùng nội dung các tab bằng `hazeSource` và truyền trạng thái qua `LocalHazeState`. Với cửa sổ hẹp, thanh tab dùng `nexusGlass` để làm mờ nội dung phía sau bằng Haze 2.1. Danh sách chừa khoảng ở đáy theo `LocalBottomChromeInset` để cuộn mục cuối lên khỏi thanh. Khi dùng thanh dọc, khoảng chừa này bằng 0. [MainShell](../app/src/main/java/com/nexus/expo/feature/main/MainShell.kt) · [Kính và khoảng chừa](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Glass.kt) · [Khoảng cuộn của lịch](../app/src/main/java/com/nexus/expo/feature/agenda/AgendaScreen.kt)

Các nút nổi trên bản đồ lấy nền từ một `HazeState` riêng đặt trên canvas. Khi camera chuyển động, bản đồ truyền `null` cho các nút để tạm dùng nền gần như đặc. Đây cũng là cách `nexusGlass` vẽ trên Android dưới 12 hoặc khi thiếu nguồn nền. Hiệu ứng cực quang và lớp màu của thẻ QR dùng shader AGSL từ Android 13, các máy cũ hơn vẽ bằng gradient của Compose. [Nguồn nền bản đồ](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [Kính](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Glass.kt) · [Shader](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Shaders.kt)

`NexusMotion` dùng lò xo cho phản hồi khi chạm và đường cong Material emphasized cho chuyển cảnh, với nhịp thoát ngắn hơn nhịp vào. `nexusClickable` thu nhỏ thành phần khi nhấn, hỗ trợ rung tùy chọn và khai báo vai trò cho trình đọc màn hình. `SharedTransitionLayout` bao quanh bộ điều hướng để thẻ lịch và đầu trang chi tiết dùng chung khóa phiên, thẻ hồ sơ và vé QR dùng chung khóa `pass`. Bật giảm chuyển động sẽ bỏ hiệu ứng biến đổi giữa hai thẻ và dừng đồng hồ chạy nền cực quang. [Quy tắc chuyển động](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Motion.kt) · [Điều hướng](../app/src/main/java/com/nexus/expo/navigation/NexusApp.kt) · [Chuyển cảnh giữa hai thẻ](../app/src/main/java/com/nexus/expo/ui/SharedTransitions.kt) · [Đồng hồ shader](../core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Shaders.kt)

## Luồng dữ liệu và quyền ghi

```mermaid
flowchart LR
    J["Asset JSON"] --> V["AssetVenueRepository"] --> VM["MapViewModel"]
    SS["SavedStateHandle"] <--> VM
    CK["ExpoClock"] --> VM
    DB["Room · dữ liệu khách hiện hành"] --> RE["Các repository"] --> VM
    VM -->|"Thêm, bỏ, đổi thứ tự"| RE
    RE -->|"Ghi cục bộ"| DB
    DB -->|"Pending"| W["SyncWorker"]
    W <-->|"Đẩy thay đổi và đọc lại"| SB["Supabase"]
    W -->|"Đối soát"| DB
    RE -->|"Đặt chỗ của tài khoản"| SB
    SB -->|"Realtime"| LV["LiveVenue"] --> RE
    VM <-->|"TourRequest và TourPlan"| RT["RouteEngine"]
    VM --> UI["MapUiState cho Canvas và bảng kéo"]
    UI -->|"Thao tác"| VM
```

- `AssetVenueRepository` giải mã JSON trên `Dispatchers.IO` ở lần đọc đầu và lập sẵn các bảng tra cứu theo ID. Các lần đọc đồng thời dùng chung một đối tượng `Venue`. ViewModel nạp `venue.nav` vào `RouteEngine` và cung cấp các ngày triển lãm cho `ExpoClock`. [AssetVenueRepository](../core/data/src/main/kotlin/com/nexus/expo/data/VenueAndSettings.kt) · [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt)
- Khi khởi động, ứng dụng đọc tùy chọn và đối chiếu tài khoản với bộ nhớ cục bộ để chọn màn hình đầu tiên. Nếu DataStore hoặc Room gặp lỗi, màn hình khởi động hiện nút thử lại. `SupabaseClientHolder` chỉ tạo client ở lần cần mạng đầu tiên trên `Dispatchers.IO` và dùng chung client cho các yêu cầu đồng thời. [Đọc trạng thái ban đầu](../app/src/main/java/com/nexus/expo/navigation/AppViewModel.kt) · [Màn hình lỗi](../app/src/main/java/com/nexus/expo/navigation/StartupScreen.kt) · [SupabaseClientHolder](../core/data/src/main/kotlin/com/nexus/expo/data/SupabaseClientHolder.kt) · [Báo cáo khởi động](agents/REPORT_startup.md)
- Trạng thái màn hình: `combine` ghép địa điểm, `MapSavedState`, kế hoạch, yêu thích, đăng ký, ghế, lịch phòng, đồng hồ và tuyến. `MapUiState.facts` ánh xạ từng ID sang trạng thái hoạt động, phiên hiện tại, kết quả lọc và số thứ tự. Bộ lọc lấy giao giữa các nhóm và hợp trong từng nhóm. Mã khớp chính xác được xếp trên tên hoặc thẻ chứa từ khóa. `FlyTo` và `ResetView` đi qua kênh sự kiện. Camera tương tác nằm trong controller, ViewModel lưu tâm world và dp/m sau khi camera ổn định 350 ms. [MapState](../app/src/main/java/com/nexus/expo/feature/map/MapState.kt) · [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)
- Ghi khi mất mạng: Với tài khoản đã đăng nhập, thay đổi lịch trình hoặc yêu thích và mục `Pending` được ghi trong giao dịch Room. WorkManager chờ mạng, chạy công việc theo tài khoản. Mỗi thay đổi có `revision` để phản hồi cho lần gửi cũ chỉ xóa phiên bản tương ứng trong hàng đợi. Sau khi gửi, worker lấy dữ liệu máy chủ và đối soát lịch nhắc. Chế độ khách dùng dữ liệu cục bộ. [SavedRepositories](../core/data/src/main/kotlin/com/nexus/expo/data/SavedRepositories.kt) · [NexusDatabase](../core/data/src/main/kotlin/com/nexus/expo/data/NexusDatabase.kt) · [SyncWorker](../core/data/src/main/kotlin/com/nexus/expo/data/SyncWorker.kt)
- Tranh chấp chỗ: Khách đăng nhập cần phản hồi máy chủ trước khi repository lưu đăng ký hoặc đặt phòng vào Room. `LiveVenue` theo dõi `sessions`, `room_busy_slots` và đăng ký của tài khoản khi ứng dụng ở tiền cảnh, có mạng và tài khoản đăng nhập khớp với chủ bộ nhớ đệm Room. Khi một trong các điều kiện này mất đi, ứng dụng gỡ kênh theo dõi. Khi kết nối lại, ứng dụng đọc lại dữ liệu máy chủ. Máy chủ giữ quyền quyết định cấp ghế, chuyển danh sách chờ và từ chối khoảng đặt phòng giao nhau. [Reservations](../core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt) · [LiveVenue](../core/data/src/main/kotlin/com/nexus/expo/data/LiveVenue.kt) · [Migration](../supabase/migrations)

## Từ nhấn giữ đến tuyến đi

```mermaid
sequenceDiagram
    actor K as Khách tham quan
    participant C as VenueCanvas
    participant H as HitTester
    participant V as MapViewModel
    participant P as PlanRepository
    participant R as RouteEngine
    K->>C: Nhấn giữ một gian
    C->>H: Tra điểm chạm với bộ lọc hiện hành
    H-->>C: Chỉ số gian hợp lệ
    C->>V: onCanvasLongPress(objectId)
    alt Gian đã có trong lịch trình
        V->>P: remove(objectId)
    else Gian mới
        V->>P: add(objectId, kind)
    end
    P-->>V: Danh sách từ Room thay đổi
    opt Còn điểm dừng áp dụng cho ngày đang xem
        V->>R: planTour từ Main Gate trên Dispatchers.Default
        R-->>V: TourPlan gồm các chặng, giờ đến và cảnh báo
    end
    V-->>C: MapUiState mới cho ghim và đường đi
    V-->>K: Bảng Lịch trình cập nhật cùng trạng thái
```

Tuyến bắt đầu ở Main Gate vào giờ mở cửa của ngày đã chọn. Với gian, ViewModel dành 20 phút cho pavilion và 12 phút cho các đối tượng khác. Với phiên, nó lấy nút của phòng cùng giờ bắt đầu, giờ kết thúc và thời lượng của phiên trong ngày. `MapScreen` tách polyline ở ranh giới tầng để tránh vẽ một đường xuyên giữa hai mặt bằng. [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)

`RouteEngineFactory` ưu tiên Rust qua UniFFI và chuyển sang Kotlin nếu khởi tạo native thất bại. Khi yêu cầu `optimizeOrder = true`, lõi sắp các phiên giờ cố định làm mốc, chèn điểm tự do theo quãng đường tăng thêm có xét thời gian còn trống, rồi dùng 2-opt để rút ngắn từng đoạn. Tuyến hiển thị thường ngày gửi `false` để giữ đúng thứ tự người dùng xếp. Nút "Tối ưu thứ tự" gọi `optimizePlan()`, hàm này tính một tuyến riêng với `optimizeOrder = true` rồi ghi `orderedStopIds` mới vào lịch trình. Cả hai lần gọi đều truyền tốc độ đi bộ và tùy chọn tránh cầu thang từ cài đặt. [RouteEngineFactory](../core/routing/src/main/kotlin/com/nexus/expo/routing/RouteEngineFactory.kt) · [Thuật toán lịch trình](../rust/nexus-core/src/itinerary.rs) · [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt)

## Mức chi tiết theo zoom

`Lod.of` lấy `d = camera.scale / density`, đơn vị dp trên mét. Ghim số thứ tự giữ chỗ trước, sau đó renderer xét nhãn của vật ở gần trước và bỏ qua nhãn đè lên vùng đã chiếm. Mảng `FloatArray(4 * 512)` lưu các hình chữ nhật tránh va chạm. Mã, tên và tên khu được đo khi chuẩn bị `MapLabels`, còn số trên ghim được đo và lưu khi xuất hiện lần đầu. [Lod](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Lod.kt) · [MapLabels](../app/src/main/java/com/nexus/expo/feature/map/render/MapLabels.kt) · [VenueCanvas](../app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

| Mức | Khoảng `d` | Nội dung ưu tiên khi đủ chỗ |
|---|---|---|
| `OVERVIEW` | `d < 1,7` | Tên khu, The Core, các cổng kèm tên (mốc định hướng "Cổng chính"), chấm đỏ trên sân khấu có phiên đang diễn ra. Gian đang chọn luôn có ghim kèm tên. |
| `DISTRICT` | `1,7 ≤ d < 4,2` | Mã gian, tên sân khấu và huy hiệu dịch vụ tô màu theo loại (ăn uống cam, vệ sinh xanh dương, sơ cứu đỏ…). Gian thông thường cần rộng ít nhất 16 dp để hiện mã. |
| `DETAIL` | `d ≥ 4,2` | Thêm logo đơn vị trên nóc gian và tên dưới mã khi gian rộng hơn 44 dp. Huy hiệu dịch vụ lớn hơn và kèm tên. |

## Chú giải trạng thái

`ObjectStatus` dùng chung cho bảng kéo và canvas. Với hội trường và sân khấu, ViewModel xét phiên đang diễn ra hoặc phiên kế tiếp trong ngày. Với phòng họp, nó so giờ đang xem với các khoảng bận. Với gian hàng, nó kết hợp `availability` trong JSON với giờ mở sàn. [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [Màu và chiều cao](../app/src/main/java/com/nexus/expo/feature/map/render/MapRenderModel.kt) · [Nét vẽ và ký hiệu](../app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

| Trạng thái | Dấu hiệu trên bản đồ | Ví dụ |
|---|---|---|
| `OPEN` · còn chỗ | Mặt trên màu nhạt của khu, mặt bên đậm màu khu; gian lớn và sân khấu đậm màu hơn. Dịch vụ là khối xám nhạt có huy hiệu màu theo loại | Phiên còn trên 15% số ghế và chưa đầy. |
| `LIMITED` · sắp đầy | Viền vàng quanh mặt trên | Phiên đã có từ 85% ghế, hoặc phòng họp có lượt đặt bắt đầu trong vòng 30 phút tới. |
| `FULL` · hết chỗ | Mặt trên ngả xám và có vạch chéo | Phiên đủ ghế hoặc giờ đang xem nằm trong khoảng phòng bận. |
| `CLOSED` · tạm đóng | Màu trầm và viền đứt, khối ngoài nhóm dịch vụ thường hạ thấp | Gian hàng sau 19 giờ, phòng họp sau 18 giờ hoặc sân khấu hết phiên trong ngày. |
| Đang chọn | Khối đủ màu khu, viền xanh thương hiệu, quầng sáng trên sàn, ghim xanh rơi xuống kèm tên; khối nâng trong 2.5D | Chỉ một `selectedId`. Đây cũng là đối tượng ở thẻ Chi tiết. |
| Trong lịch trình | Ghim tròn xanh có số thứ tự, nối bằng lộ trình xanh có mũi tên chỉ hướng; ban đêm lộ trình phát sáng | Có thể ghim nhiều gian. Phiên được ghim qua phòng tổ chức. |
| Đang diễn ra, yêu thích | Chấm hoặc nhãn `LIVE` cho phiên đang chạy, chấm hồng cho gian yêu thích ở mức zoom phù hợp | Các dấu này có thể cùng xuất hiện với trạng thái sức chứa. |
| Ngoài bộ lọc | Khối mờ và dẹt, bỏ qua khi nhấn giữ | Gian đang chọn giữ độ nổi và bảng kéo gắn nhãn `hidden_by_filter`. |
