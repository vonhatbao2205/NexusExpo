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

1. `SceneModel` chuẩn bị tọa độ của tầng dưới dạng `FloatArray`, phân nhóm mặt sàn, khối và nét trang trí. Khi xem L2, các mảng nền L1 bên dưới làm mốc định hướng. `ProjectedScene` chiếu hình, tính khung bao, độ sâu và tập mặt trúng chạm cho từng đối tượng. Danh sách khối được sắp từ sau ra trước, lưới truy vấn dùng ô rộng 24 đơn vị scene. [SceneModel](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/SceneModel.kt) · [ProjectedScene](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/ProjectedScene.kt)
2. `MapScreen` giữ cảnh bằng `remember(model, tilt, render, lift)`. Khi đổi góc nhìn hoặc khi gian được nâng lên, từng bước hoạt ảnh có hình học mới. Thay đổi `render`, chẳng hạn một tuyến mới, cũng có thể dựng lại cảnh. `ScenePaths` lấy `Path` cũ từ pool, gọi `rewind()` rồi nạp tọa độ mới. Camera nằm ngoài các khóa này. [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [ScenePaths và PathPool](../app/src/main/java/com/nexus/expo/feature/map/render/ScenePaths.kt)
3. Canvas vẽ nền, trang trí, các đoạn tuyến của tầng, bóng và khối theo độ sâu. Nhãn, ghim và vòng chọn dùng tọa độ pixel sau biến đổi camera để vẫn đọc được khi thu nhỏ. Một lần pan/zoom chỉ đổi biến đổi của hình học đã chiếu, sau đó bố trí lại nhãn theo vùng nhìn và mức chi tiết. Màu mặt trên, màu mặt bên, độ mờ và thứ tự ghim có sẵn trong các mảng của `MapRenderModel`. [VenueCanvas](../app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) · [MapRenderModel](../app/src/main/java/com/nexus/expo/feature/map/render/MapRenderModel.kt)
4. Nhận chạm dùng cùng các mặt hiện trên màn hình, kể cả mặt bên và chỏm vòm. Đảo camera đưa pixel về scene. Grid lọc ứng viên theo khung bao rồi `HitTester` thử điểm trong đa giác theo quy tắc chẵn lẻ. Trong vùng chồng lấn, mặt thuộc đối tượng có độ sâu lớn nhất nhận chạm. Dung sai 14 dp chỉ quyết định theo khoảng cách tới cạnh khi không có hình nào chứa điểm. Phép đảo về sàn được dùng riêng để lưu tâm camera theo tọa độ world. [HitTester](../core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt) · [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [Công thức tọa độ](../README.md#từ-tọa-độ-địa-điểm-đến-điểm-chạm)

Màn hình 3D đi theo một nhánh riêng. Khi mở `ImmersiveRoute`, `Venue3DView` mới gọi `rememberEngine()` của SceneView. Từ `Venue`, màn hình dựng các khối hộp, trụ, cầu và bề mặt nền, cho phép quay camera và tách tầng để nhìn vào bên trong. [Màn hình 3D](../app/src/main/java/com/nexus/expo/feature/immersive/ImmersiveScreen.kt) · [Venue3DView](../feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt)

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

- Dữ liệu nền: `AssetVenueRepository` đọc và giải mã asset một lần dưới mutex. ViewModel nạp `venue.nav` vào `RouteEngine` và cung cấp các ngày triển lãm cho `ExpoClock`. [AssetVenueRepository](../core/data/src/main/kotlin/com/nexus/expo/data/VenueAndSettings.kt) · [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt)
- Trạng thái màn hình: `combine` ghép địa điểm, `MapSavedState`, kế hoạch, yêu thích, đăng ký, ghế, lịch phòng, đồng hồ và tuyến. `MapUiState.facts` ánh xạ từng ID sang trạng thái hoạt động, phiên hiện tại, kết quả lọc và số thứ tự. Bộ lọc lấy giao giữa các nhóm và hợp trong từng nhóm. Mã khớp chính xác được xếp trên tên hoặc thẻ chứa từ khóa. `FlyTo` và `ResetView` đi qua kênh sự kiện. Camera tương tác nằm trong controller, ViewModel lưu tâm world và dp/m sau khi camera ổn định 350 ms. [MapState](../app/src/main/java/com/nexus/expo/feature/map/MapState.kt) · [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [MapScreen](../app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)
- Ghi khi mất mạng: Với tài khoản đã đăng nhập, thay đổi lịch trình hoặc yêu thích và mục `Pending` được ghi trong giao dịch Room. WorkManager chờ mạng, chạy công việc theo tài khoản. Mỗi thay đổi có `revision` để phản hồi cho lần gửi cũ chỉ xóa phiên bản tương ứng trong hàng đợi. Sau khi gửi, worker lấy dữ liệu máy chủ và đối soát lịch nhắc. Chế độ khách dùng dữ liệu cục bộ. [SavedRepositories](../core/data/src/main/kotlin/com/nexus/expo/data/SavedRepositories.kt) · [NexusDatabase](../core/data/src/main/kotlin/com/nexus/expo/data/NexusDatabase.kt) · [SyncWorker](../core/data/src/main/kotlin/com/nexus/expo/data/SyncWorker.kt)
- Tranh chấp chỗ: Khách đăng nhập cần phản hồi máy chủ trước khi repository lưu đăng ký hoặc đặt phòng vào Room. `LiveVenue` theo dõi `sessions`, `room_busy_slots` và đăng ký của tài khoản khi ứng dụng ở tiền cảnh và có mạng. Việc kết nối lại hoặc nhận thay đổi kích hoạt đọc lại dữ liệu. Máy chủ giữ quyền quyết định cấp ghế, chuyển danh sách chờ và từ chối khoảng đặt phòng giao nhau. [Reservations](../core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt) · [LiveVenue](../core/data/src/main/kotlin/com/nexus/expo/data/LiveVenue.kt) · [Migration](../supabase/migrations)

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
| `OVERVIEW` | `d < 1,7` | Tên khu, The Core, biểu tượng lối vào, chấm đỏ trên sân khấu có phiên đang diễn ra. Gian đang chọn vẫn có thể hiện mã. |
| `DISTRICT` | `1,7 ≤ d < 4,2` | Mã gian, tên sân khấu và biểu tượng dịch vụ. Gian thông thường cần rộng ít nhất 15 dp để hiện mã. |
| `DETAIL` | `d ≥ 4,2` | Thêm logo đơn vị trên nóc gian và tên dưới mã khi gian rộng hơn 44 dp. Biểu tượng dịch vụ lớn hơn và có thể kèm tên. |

## Chú giải trạng thái

`ObjectStatus` dùng chung cho bảng kéo và canvas. Với hội trường và sân khấu, ViewModel xét phiên đang diễn ra hoặc phiên kế tiếp trong ngày. Với phòng họp, nó so giờ đang xem với các khoảng bận. Với gian hàng, nó kết hợp `availability` trong JSON với giờ mở sàn. [MapViewModel](../app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [Màu và chiều cao](../app/src/main/java/com/nexus/expo/feature/map/render/MapRenderModel.kt) · [Nét vẽ và ký hiệu](../app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

| Trạng thái | Dấu hiệu trên bản đồ | Ví dụ |
|---|---|---|
| `OPEN` · còn chỗ | Khối mang màu khu, dịch vụ dùng màu nền riêng | Phiên còn trên 15% số ghế và chưa đầy. |
| `LIMITED` · sắp đầy | Viền vàng quanh mặt trên | Phiên đã có từ 85% ghế, hoặc phòng họp có lượt đặt bắt đầu trong vòng 30 phút tới. |
| `FULL` · hết chỗ | Mặt trên có vạch chéo | Phiên đủ ghế hoặc giờ đang xem nằm trong khoảng phòng bận. |
| `CLOSED` · tạm đóng | Màu trầm và viền đứt, khối ngoài nhóm dịch vụ thường hạ thấp | Gian hàng sau 19 giờ, phòng họp sau 18 giờ hoặc sân khấu hết phiên trong ngày. |
| Đang chọn | Viền nổi và vòng lan, khối nâng trong 2.5D | Chỉ một `selectedId`. Đây cũng là đối tượng ở thẻ Chi tiết. |
| Trong lịch trình | Ghim có số thứ tự | Có thể ghim nhiều gian. Phiên được ghim qua phòng tổ chức. |
| Đang diễn ra, yêu thích | Chấm hoặc nhãn `LIVE` cho phiên đang chạy, chấm hồng cho gian yêu thích ở mức zoom phù hợp | Các dấu này có thể cùng xuất hiện với trạng thái sức chứa. |
| Ngoài bộ lọc | Khối mờ và dẹt, bỏ qua khi nhấn giữ | Gian đang chọn giữ độ nổi và bảng kéo gắn nhãn `hidden_by_filter`. |
