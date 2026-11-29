<p align="center">
  <img src="docs/branding/n-colour/2-night-duo.png" width="112" height="112" alt="Biểu tượng Nexus N: hai nét chữ N, một trắng một xanh, lồng vào nhau trên nền xanh đêm">
</p>

<h1 align="center">NEXUS EXPO 2026</h1>

<p align="center">
  <b>Bản đồ tương tác cho một triển lãm công nghệ, vẽ trên một Canvas duy nhất.</b><br>
  278 gian hàng, hội trường, phòng họp và điểm dịch vụ trên hai tầng. Kéo, chụm để phóng to, chạm đúng từng gian,<br>
  lọc theo khu và trạng thái, lên lịch trình đi bộ và giữ chỗ ngay trên điện thoại Android.
</p>

<p align="center">
  <a href="https://github.com/vonhatbao2205/NexusExpo/releases/latest"><img alt="Bản phát hành mới nhất" src="https://img.shields.io/github/v/release/vonhatbao2205/NexusExpo?style=flat-square&color=4353FF&label=release"></a>
  <a href="https://github.com/vonhatbao2205/NexusExpo/actions/workflows/android.yml"><img alt="CI: Android và Rust" src="https://img.shields.io/github/actions/workflow/status/vonhatbao2205/NexusExpo/android.yml?style=flat-square&label=CI"></a>
  <img alt="Android 8.0 trở lên" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
  <img alt="Kotlin và Jetpack Compose" src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white">
  <img alt="Lõi định tuyến Rust qua UniFFI" src="https://img.shields.io/badge/Rust-UniFFI-B7410E?style=flat-square&logo=rust&logoColor=white">
  <img alt="Supabase" src="https://img.shields.io/badge/Supabase-Auth%20%C2%B7%20Realtime-3ECF8E?style=flat-square&logo=supabase&logoColor=white">
  <img alt="3D bằng Filament" src="https://img.shields.io/badge/3D-Filament-0D1220?style=flat-square">
</p>

<p align="center">
  Đề tài 4 · Sơ đồ phòng hội nghị/triển lãm · Môn Phát triển phần mềm cho thiết bị di động
</p>

<h3 align="center">
  <a href="https://github.com/vonhatbao2205/NexusExpo/releases/latest"><ins>Tải APK</ins></a> &nbsp;·&nbsp;
  <a href="#video"><ins>Xem video showcase</ins></a> &nbsp;·&nbsp;
  <a href="#doi-chieu"><ins>Đối chiếu yêu cầu đề</ins></a>
</h3>

<p align="center">
  <a href="#video"><picture><source srcset="docs/media/readme/hero.webp" type="image/webp"><img src="docs/media/readme/hero.poster.jpg" width="960" alt="Mô hình 3D của khu triển lãm lúc chạng vạng: sáu khu màu xếp quanh vòng Nexus Ring, chữ NEXUS EXPO 2026 hiện giữa khung hình"></picture></a>
  <br>
  <sub>Cảnh mở đầu của video: chính mô hình <code>nexus_venue.glb</code> mà màn hình 3D trong app dùng, dựng ánh sáng và render bằng Blender.</sub>
</p>

<p align="center">
  <a href="#tuong-tac">Tương tác trên bản đồ</a> ·
  <a href="#mot-canvas">Một Canvas</a> ·
  <a href="#doi-chieu">Đối chiếu</a> ·
  <a href="#ung-dung">Các phần khác</a> ·
  <a href="#dia-diem">Địa điểm</a> ·
  <a href="#chay">Chạy ứng dụng</a> ·
  <a href="#kien-truc">Kiến trúc</a> ·
  <a href="#toa-do">Tọa độ và hit-testing</a> ·
  <a href="#hieu-nang">Hiệu năng</a> ·
  <a href="#nhat-ky-ai">Nhật ký AI</a>
</p>

> [!NOTE]
> Cài bản APK trên trang Releases (Android 8.0 trở lên) là thử được ngay. Đăng nhập bằng tài khoản demo `demo@nexusexpo.app` / `NexusDemo2026!`, hoặc chọn **Continue as guest** để dùng toàn bộ ứng dụng không cần mạng.

<table>
  <tr>
    <td width="25%" valign="top">
      <h3>Một Canvas, 278 đối tượng</h3>
      Cả bản đồ là một lời gọi <code>Canvas()</code>: gian, phòng, sân khấu và ảnh địa danh đều là hình vẽ bên trong, không có View riêng cho từng đối tượng. Tầng L1 có 213 đối tượng, tầng L2 có 65.
    </td>
    <td width="25%" valign="top">
      <h3>Chạm đúng sau Pan và Zoom</h3>
      Điểm chạm được đảo qua camera rồi thử trên đúng hình đang vẽ. Một bài test tự động chạm 4.170 lần vào cả 278 đối tượng ở nhiều góc nghiêng và vị trí camera.
    </td>
    <td width="25%" valign="top">
      <h3>Một nguồn trạng thái</h3>
      Canvas, bộ lọc và Bottom Sheet cùng đọc <code>MapViewModel</code>. Xoay máy vẫn giữ gian đang chọn, bộ lọc, tầng và vị trí camera.
    </td>
    <td width="25%" valign="top">
      <h3>Trung vị 9 ms mỗi khung</h3>
      Lớp nền được ghi thành display list, khi kéo chỉ dịch một texture. Đo khi kéo bản đồ ở mức chi tiết trên vivo V2338A, Android 16, bản 2.1.5.
    </td>
  </tr>
</table>

<a id="video"></a>

## Video showcase

<p align="center">
  <a href="https://drive.google.com/file/d/1hWbxb-hthZVRs2qAgveWzWYzKQulKeNg/view?usp=sharing"><img src="docs/media/readme/wall.poster.jpg" width="720" alt="Các màn hình của NEXUS EXPO xếp thành một vòng cong trên nền tối"></a>
</p>

Video trình diễn: [xem trên Google Drive](https://drive.google.com/file/d/1hWbxb-hthZVRs2qAgveWzWYzKQulKeNg/view?usp=sharing)

Video dài 4 phút 48 giây, 2560×1440, 60 khung hình mỗi giây, có thuyết minh tiếng Việt. Mọi cảnh trên điện thoại là ứng dụng thật chạy trên Android Emulator, ghi qua gRPC ở đúng 60 Hz; vòng tròn trên màn hình là vị trí ngón tay lấy từ dữ liệu chạm đã ghi. Cách quay và dựng nằm trong [tools/showcase](tools/showcase/README.md).

| Thời điểm | Nội dung | Thời điểm | Nội dung |
|---|---|---|---|
| 0:00 | Mở đầu, mô hình 3D | 2:45 | Chủ đề tối |
| 0:16 | Bản đồ tổng quan | 2:50 | 2D và 2.5D, tầng L2, phòng họp |
| 0:30 | Pan có giới hạn biên | 3:12 | Lịch trình và lõi Rust |
| 0:44 | Pinch-to-Zoom | 3:21 | Bản đồ ban đêm, mô hình 3D |
| 0:58 | Chạm chọn, hit-testing | 3:35 | Agenda, Exhibitors |
| 1:20 | Trạng thái, chú giải | 3:48 | Thẻ vào cổng hologram |
| 1:38 | Tìm kiếm, bộ lọc | 3:58 | Tài khoản, tiếng Việt |
| 2:01 | Bottom Sheet, đồng bộ hai chiều | 4:07 | Các màn hình khác |
| 2:24 | Reset View | 4:15 | Kiến trúc, kiểm thử |
| 2:33 | Xoay màn hình | 4:30 | Kết |

<a id="tuong-tac"></a>

## Tương tác trên bản đồ

<table>
<tr>
<td width="50%" valign="middle">

### Pan có giới hạn biên

Kéo một ngón theo mọi hướng. Sau mỗi lần dịch, camera giữ tâm phần màn hình nhìn thấy nằm trong khung bao của cảnh, nên kéo mạnh tới đâu bản đồ cũng dừng ở biên và không trôi hẳn khỏi màn hình.

[Camera.kt](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) · [Xử lý cử chỉ](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

</td>
<td width="50%">
  <picture><source srcset="docs/media/readme/pan.webp" type="image/webp"><img src="docs/media/readme/pan.poster.jpg" width="100%" alt="Kéo bản đồ bằng một ngón, kéo mạnh sang phải thì bản đồ dừng ở biên"></picture>
</td>
</tr>
<tr>
<td width="50%">
  <picture><source srcset="docs/media/readme/pinch.webp" type="image/webp"><img src="docs/media/readme/pinch.poster.jpg" width="100%" alt="Chụm hai ngón phóng to quanh điểm vàng đánh dấu tâm zoom"></picture>
</td>
<td width="50%" valign="middle">

### Pinch-to-Zoom quanh tâm hai ngón

Điểm vàng trong clip là tâm zoom. Điểm bản đồ dưới hai ngón đứng yên suốt cử chỉ vì độ dời mới được tính theo `o′ = F − (F − o)·s′/s`. Tỷ lệ bị chặn ở cả hai đầu. Phóng gần, mỗi gian hiện logo, tên đơn vị và lĩnh vực; chạm hai lần cũng phóng to.

[Camera.kt](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) · [MapCameraController](app/src/main/java/com/nexus/expo/feature/map/render/MapCameraController.kt)

</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Chạm chọn và hit-testing

Sau khi kéo và phóng to, hai điểm chạm cách nhau 30 px vẫn chọn đúng G08 rồi G07, hai gian sát vách. Gian được chọn nâng lên, viền xanh và có ghim tên. Chạm lại hoặc chạm nền để bỏ chọn; các gian khác giữ nguyên trạng thái.

[HitTester](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt) · [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt)

</td>
<td width="50%">
  <picture><source srcset="docs/media/readme/hit-test.webp" type="image/webp"><img src="docs/media/readme/hit-test.poster.jpg" width="100%" alt="Chạm sát mép hai gian G08 và G07, mỗi lần chọn đúng một gian"></picture>
</td>
</tr>
<tr>
<td width="50%">
  <picture><source srcset="docs/media/readme/states.webp" type="image/webp"><img src="docs/media/readme/states.poster.jpg" width="100%" alt="Kéo thanh giờ mô phỏng, trạng thái các gian đổi theo giờ"></picture>
</td>
<td width="50%" valign="middle">

### Trạng thái và bảng chú giải

Còn chỗ, sắp đầy (viền vàng), hết chỗ (vạch chéo), tạm đóng (nét đứt), đang chọn và nằm ngoài bộ lọc (mờ, hạ thấp). Kéo đồng hồ mô phỏng từ 10:40 tới 19:15 để thấy trạng thái đổi theo giờ; sau 18:30 bản đồ chuyển sang bảng màu đêm. Bảng chú giải mở thành sheet ở nửa dưới, bản đồ vẫn hiện phía trên.

[Bảng chú giải](app/src/main/java/com/nexus/expo/feature/map/sheet/Modals.kt) · [Màu theo trạng thái](app/src/main/java/com/nexus/expo/feature/map/render/MapRenderModel.kt) · [Chú giải chi tiết](docs/ARCHITECTURE.md#chú-giải-trạng-thái)

</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Tìm kiếm

Tìm theo mã gian, tên đơn vị, sản phẩm hoặc tên phiên trong ngày. Gian không khớp mờ đi, ô tìm kiếm hiện số kết quả, chạm một kết quả thì camera bay tới gian đó. Khi không có kết quả, bản đồ hiện thông báo kèm nút xóa bộ lọc.

[Ô tìm kiếm](app/src/main/java/com/nexus/expo/feature/map/MapChrome.kt) · [Thông báo không có kết quả](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)

</td>
<td width="50%">
  <picture><source srcset="docs/media/readme/search.webp" type="image/webp"><img src="docs/media/readme/search.poster.jpg" width="100%" alt="Gõ robot vào ô tìm kiếm, các gian không khớp mờ đi"></picture>
</td>
</tr>
<tr>
<td width="50%">
  <picture><source srcset="docs/media/readme/filters.webp" type="image/webp"><img src="docs/media/readme/filters.poster.jpg" width="100%" alt="Chọn khu Robotics, loại Booths và trạng thái Available trong sheet bộ lọc"></picture>
</td>
<td width="50%" valign="middle">

### Bộ lọc

Lọc theo khu, loại và trạng thái, kết hợp được với từ khóa. Viên tìm kiếm thu gọn vẫn hiện số kết quả và số điều kiện đang áp dụng, một chạm vào nút X là trở về đầy đủ. Gian đang chọn được giữ, và bảng kéo ghi "Not in filter" nếu gian đó nằm ngoài kết quả.

[Bộ lọc](app/src/main/java/com/nexus/expo/feature/map/sheet/Modals.kt) · [MapFilter](app/src/main/java/com/nexus/expo/feature/map/MapState.kt)

</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Bottom Sheet đồng bộ hai chiều

Thu gọn, sheet hiện mã, tên và trạng thái gian đang chọn, hoặc tóm tắt lịch trình. Mở rộng, phần chi tiết cuộn được và bản đồ vẫn còn phía trên. Nhấn giữ một gian trên Canvas thì điểm dừng mới vào danh sách và số thứ tự hiện ngay trên bản đồ. Xóa một dòng trong sheet thì ghim trên bản đồ biến mất; chạm một dòng thì camera đổi tầng nếu cần rồi bay tới gian đó.

[Bảng kéo](app/src/main/java/com/nexus/expo/feature/map/sheet/MapSheetContent.kt) · [PlanTab](app/src/main/java/com/nexus/expo/feature/map/sheet/PlanTab.kt)

</td>
<td width="50%">
  <picture><source srcset="docs/media/readme/bottom-sheet.webp" type="image/webp"><img src="docs/media/readme/bottom-sheet.poster.jpg" width="100%" alt="Xóa một dòng trong lịch trình, ghim số 6 trên bản đồ biến mất"></picture>
</td>
</tr>
<tr>
<td width="50%">
  <picture><source srcset="docs/media/readme/reset.webp" type="image/webp"><img src="docs/media/readme/reset.poster.jpg" width="100%" alt="Bấm Reset View, camera trượt về toàn cảnh, bộ lọc 22 kết quả và gian đang chọn vẫn còn"></picture>
</td>
<td width="50%" valign="middle">

### Reset View

Một chạm đưa camera về khung nhìn toàn tầng bằng chuyển động mượt. Bộ lọc, lịch trình và gian đang chọn giữ nguyên.

[MapCameraController](app/src/main/java/com/nexus/expo/feature/map/render/MapCameraController.kt)

</td>
</tr>
<tr>
<td width="50%" valign="middle">

### Xoay màn hình

`MapSavedState` trong `SavedStateHandle` lưu đối tượng đang chọn, bộ lọc, tầng, chế độ nhìn, thẻ đang mở và camera, nên xoay máy không mất trạng thái. Ở chiều ngang, thanh điều hướng chuyển sang cột bên trái, bảng kéo hẹp lại còn tối đa 520 dp và khi thu gọn chỉ hiện phần đầu.

[MapState](app/src/main/java/com/nexus/expo/feature/map/MapState.kt) · [Khôi phục camera](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)

</td>
<td width="50%">
  <picture><source srcset="docs/media/readme/rotate.webp" type="image/webp"><img src="docs/media/readme/rotate.poster.jpg" width="100%" alt="Xoay điện thoại sang ngang rồi xoay lại, bộ lọc và gian đang chọn được giữ"></picture>
</td>
</tr>
</table>

<a id="mot-canvas"></a>

## Một Canvas cho toàn bộ sơ đồ

Toàn bộ sơ đồ là một lời gọi `Canvas()` duy nhất trong `VenueCanvas`. Chính composable đó nhận cử chỉ (kéo, chụm, chạm, nhấn giữ) và mang mô tả trợ năng ("Venue map, 213 objects on Expo Floor"). Mọi gian hàng, phòng, sân khấu, ảnh địa danh, nhãn và ghim đều được vẽ trong khối vẽ của nó; không đối tượng nào có Button, View hay composable riêng. Hình học lấy từ `ProjectedScene`, màu và trạng thái từ `MapRenderModel`, cả hai gói trong `LevelFrame`, và hit-testing thử trên đúng những hình đó.

```kotlin
Canvas(
    modifier = modifier.fillMaxSize().clipToBounds().mapGestures(controller, onTap, onLongPress),
    contentDescription = contentDescription,
) {
    // tầng hiện tại: nền, phát sáng, chữ; khi đổi tầng thêm tầng cũ mờ dần; cuối cùng là hiệu ứng
}
```

Bên trong khối vẽ, mỗi loại nội dung giữ một bản ghi riêng (`GraphicsLayer`, tức một display list). Mỗi thay đổi chỉ ghi lại phần nó ảnh hưởng, phần còn lại được phát lại:

| Phần | Vẽ gì | Ghi lại khi nào |
|---|---|---|
| Nền | Mặt sàn, tuyến đường, các khối nhà theo thứ tự xa gần | Khi dữ liệu đổi hoặc zoom sang nấc mới. Lúc kéo, chỉ dịch một texture đã render sẵn |
| Phát sáng | Tuyến đường mờ sáng (shader AGSL) | Mỗi khung, chỉ có ban đêm khi lịch trình có tuyến |
| Chữ | Tên khu, mã gian, logo, ghim lịch trình và ghim gian đang chọn | Khi camera, dữ liệu tầng hoặc hiệu ứng rơi của ghim thay đổi; khung khác chỉ phát lại |
| Hiệu ứng | Chấm LIVE, vòng định vị | Mỗi khung, chỉ khi có hoạt ảnh |

Một nhịp của chấm LIVE vì vậy chỉ vẽ vài hình tròn và phát lại các bản ghi khác, còn một lần kéo ghi lại lớp chữ và dịch texture nền. Khi đổi tầng, tầng mới được vẽ đục và tầng cũ mờ dần phía trên nó, lấy từ texture nền và bản ghi chữ cuối cùng của chính nó, co giãn theo camera đang lướt. Các tầng được khóa theo id, nên tầng cũ không phải ghi lại gì.

Trên Android, các lệnh của `DrawScope` cuối cùng vẽ lên `android.graphics.Canvas` của nền tảng; hai chỗ trong mã còn gọi thẳng `nativeCanvas`, để vẽ bitmap bóng mềm và logo in nghiêng theo mái gian.

[VenueCanvas.kt](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) · [BaseLayer.kt](app/src/main/java/com/nexus/expo/feature/map/render/BaseLayer.kt) · [Chuỗi dựng hình](docs/ARCHITECTURE.md)

<a id="doi-chieu"></a>

## Đối chiếu yêu cầu đề

| Mục | Yêu cầu | Trong ứng dụng | Mã nguồn |
|---|---|---|---|
| 2.1 | 50 đến 250 đối tượng trên một Canvas, có phân khu, lối đi, nhãn | L1 có 213, L2 có 65 đối tượng; L1 chia 7 khu (The Core và 6 nhà triển lãm), mỗi khu có màu và nhãn riêng, ngăn cách bằng lối đi và sân | [Dữ liệu](app/src/main/assets/venue/nexus_expo_2026.json) · [Bộ sinh](tools/venuegen/generate.py) |
| 2.1 | Ít nhất 3 trạng thái trực quan | Còn chỗ, sắp đầy, hết chỗ, tạm đóng, đang chọn, ngoài bộ lọc; phân biệt bằng màu, viền, vạch chéo, nét đứt, độ nâng và độ mờ | [MapRenderModel](app/src/main/java/com/nexus/expo/feature/map/render/MapRenderModel.kt) |
| 2.1 | Pan có giới hạn | Tâm vùng nhìn thấy bị giữ trong khung bao của cảnh | [Camera.clamp](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) |
| 2.1 | Pinch quanh tâm hai ngón, có giới hạn tỷ lệ | `zoomAround` giữ điểm dưới hai ngón đứng yên, `ZoomLimits` chặn hai đầu | [Camera.zoomAround](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) |
| 2.1 | Hit-testing đúng sau Pan, Zoom và sát biên | Đảo camera, lọc ứng viên bằng lưới không gian, thử chẵn lẻ; test 4.170 lần chạm | [HitTester](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt) · [VenueCentroidTest](core/map-engine/src/test/kotlin/com/nexus/expo/mapengine/VenueCentroidTest.kt) |
| 2.1 | Phản hồi khi chọn, bỏ chọn | Gian nâng lên, viền xanh, ghim tên; bỏ chọn trả về đúng trạng thái cũ | [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) |
| 2.2 | Bảng chú giải | Sheet giải thích mọi màu, ký hiệu, trạng thái, mở từ cột công cụ | [Modals.kt](app/src/main/java/com/nexus/expo/feature/map/sheet/Modals.kt) |
| 2.2 | Bộ lọc hoặc tìm kiếm, hiện điều kiện, xóa, báo khi không có kết quả | Từ khóa, khu, loại, trạng thái; viên tìm kiếm hiện số kết quả và số điều kiện; thẻ "No places match" | [MapChrome](app/src/main/java/com/nexus/expo/feature/map/MapChrome.kt) · [MapScreen](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) |
| 2.2 | Reset View mượt, không xóa bộ lọc hay lựa chọn | Camera bay về khung nhìn toàn tầng | [MapCameraController](app/src/main/java/com/nexus/expo/feature/map/render/MapCameraController.kt) |
| 2.3 | Bottom Sheet thu gọn, mở rộng, cuộn được | Ba thẻ Khám phá, Chi tiết, Lịch trình | [MapSheetContent](app/src/main/java/com/nexus/expo/feature/map/sheet/MapSheetContent.kt) |
| 2.3 | Định vị từ sheet, xóa từng mục, đồng bộ hai chiều | Chạm dòng để bay tới gian, xóa dòng thì số thứ tự trên bản đồ cập nhật ngay | [PlanTab](app/src/main/java/com/nexus/expo/feature/map/sheet/PlanTab.kt) |
| 3.1 | Một bề mặt Canvas, dữ liệu tách khỏi lớp vẽ | Một lời gọi `Canvas()` trong `VenueCanvas` vẽ toàn bộ sơ đồ từ `LevelFrame`; dữ liệu nằm ở `Venue` và `MapUiState` | [Một Canvas](#mot-canvas) |
| 3.2 | Chuyển đổi tọa độ màn hình và bản đồ | Phép chiếu 2.5D và camera `screen = q·s + o` cùng phép đảo | [Tọa độ](#toa-do) |
| 3.3 | Tách dữ liệu, trạng thái, lớp vẽ; giữ trạng thái khi xoay | `MapSavedState` trong `SavedStateHandle`; giao diện dọc và ngang | [Quản lý trạng thái](#trang-thai) |
| 3.4 | Không tạo lại đối tượng nặng khi vẽ, chỉ vẽ lại khi cần | `PathPool`, nét vẽ và chữ tính sẵn, lớp nền ghi thành display list | [Hiệu năng](#hieu-nang) |
| 5.3 | Video 1 đến 5 phút | 4 phút 48 giây, có mốc thời gian cho từng thao tác | [Video](#video) |
| 5.4, 5.5 | README và nhật ký sử dụng AI Agent | Tài liệu này, có tóm tắt nhật ký AI ở cuối và nhật ký đầy đủ riêng | [Nhật ký AI](#nhat-ky-ai) · [Bản đầy đủ](docs/AI_USAGE.md) |

<a id="ung-dung"></a>

## Các phần khác của ứng dụng

<table>
  <tr>
    <td width="50%" valign="top">
      <picture><source srcset="docs/media/readme/views.webp" type="image/webp"><img src="docs/media/readme/views.poster.jpg" width="100%" alt="Chuyển giữa mặt bằng 2D và mô hình 2.5D, rồi sang tầng L2"></picture>
      <h3>Hai góc nhìn, hai tầng</h3>
      Chuyển giữa mặt bằng 2D và mô hình nghiêng 2.5D. Khi đổi tầng, mặt sàn cũ trượt xuống và mờ đi, mặt sàn mới trượt vào. Tầng L2 có Summit Hall, bốn studio, mười hai phòng họp xem và đặt được theo khung giờ.
      <br><br>
      <a href="app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt">Màn hình bản đồ</a> · <a href="core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt">Đăng ký và đặt phòng</a>
    </td>
    <td width="50%" valign="top">
      <picture><source srcset="docs/media/readme/night-3d.webp" type="image/webp"><img src="docs/media/readme/night-3d.poster.jpg" width="100%" alt="Bản đồ ban đêm với tuyến đường phát sáng bên cạnh mô hình 3D tách hai tầng"></picture>
      <h3>Ban đêm và mô hình 3D</h3>
      Từ 18 giờ 30 theo đồng hồ triển lãm, hoặc ngay khi bật chủ đề tối, bản đồ chuyển sang bảng màu đêm và tuyến đường phát sáng. Nút 3D mở mô hình Filament xoay được và tách được hai tầng; engine chỉ được tạo khi màn hình 3D mở.
      <br><br>
      <a href="feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt">Mô hình 3D</a> · <a href="app/src/main/java/com/nexus/expo/core/ExpoClock.kt">Đồng hồ triển lãm</a>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <picture><source srcset="docs/media/readme/lists.webp" type="image/webp"><img src="docs/media/readme/lists.poster.jpg" width="100%" alt="Lịch chương trình theo giờ và danh bạ đơn vị với dải chữ cái"></picture>
      <h3>Lịch chương trình và danh bạ</h3>
      Lịch xếp phiên theo giờ, nhảy được tới thời điểm hiện tại; chạm thẻ phiên để mở trang chi tiết, đăng ký hoặc vào danh sách chờ. Danh bạ 216 đơn vị lọc theo khu, hoặc kéo dọc dải chữ cái để tìm theo tên.
      <br><br>
      <a href="app/src/main/java/com/nexus/expo/feature/agenda/AgendaScreen.kt">Lịch chương trình</a> · <a href="app/src/main/java/com/nexus/expo/feature/session/SessionDetail.kt">Chi tiết phiên</a> · <a href="app/src/main/java/com/nexus/expo/feature/exhibitors/ExhibitorsScreen.kt">Danh bạ</a>
    </td>
    <td width="50%" valign="top">
      <picture><source srcset="docs/media/readme/badge.webp" type="image/webp"><img src="docs/media/readme/badge.poster.jpg" width="100%" alt="Thẻ vào cổng với dải màu hologram đổi theo độ nghiêng điện thoại"></picture>
      <h3>Thẻ vào cổng hologram</h3>
      Chạm thẻ trong hồ sơ để mở mã QR. Dải màu trên nền thẻ đổi theo độ nghiêng của điện thoại, đọc từ cảm biến trọng lực. Mã QR nằm trên lớp hiệu ứng nên vẫn dễ quét, và độ sáng màn hình được tăng khi thẻ đang mở.
      <br><br>
      <a href="app/src/main/java/com/nexus/expo/feature/profile/BadgeAndSettings.kt">Thẻ QR và cài đặt</a> · <a href="app/src/main/java/com/nexus/expo/ui/Tilt.kt">Cảm biến nghiêng</a>
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <picture><source srcset="docs/media/readme/account.webp" type="image/webp"><img src="docs/media/readme/account.poster.jpg" width="100%" alt="Trang giới thiệu, màn hình đăng nhập và giao diện tiếng Việt"></picture>
      <h3>Tài khoản, ngôn ngữ, chủ đề</h3>
      Khi vuốt qua các trang giới thiệu, hình minh họa và chữ trượt với tốc độ khác nhau; nền cực quang tiếp tục ở màn hình đăng nhập. Tài khoản Supabase đồng bộ lịch trình, yêu thích, đăng ký phiên và lịch đặt phòng giữa các máy. Giao diện có tiếng Anh và tiếng Việt, chủ đề sáng, tối hoặc theo hệ thống.
      <br><br>
      <a href="app/src/main/java/com/nexus/expo/feature/onboarding/OnboardingScreen.kt">Giới thiệu</a> · <a href="app/src/main/java/com/nexus/expo/feature/auth/AuthScreens.kt">Đăng nhập</a> · <a href="app/src/main/res/values-vi/strings.xml">Bản dịch tiếng Việt</a>
    </td>
    <td width="50%" valign="top">
      <picture><source srcset="docs/media/readme/wall.webp" type="image/webp"><img src="docs/media/readme/wall.poster.jpg" width="100%" alt="Các màn hình của ứng dụng xếp thành một vòng cong"></picture>
      <h3>Dọc và ngang</h3>
      Thanh tab bằng kính nổi ở đáy cửa sổ hẹp; từ mức chiều rộng trung bình của Material 3 Adaptive, các tab chuyển sang cột bên trái. Ở màn hình ngang, Lịch và Nhà triển lãm dùng hàng ngày và thẻ khu một dòng, dải chữ cái co theo chiều cao, thẻ vào cổng nằm ngang để mã QR giữ nguyên kích thước.
      <br><br>
      <a href="app/src/main/java/com/nexus/expo/feature/main/MainShell.kt">Thanh điều hướng</a> · <a href="docs/perf/SCREENSHOTS.md">Ảnh chuẩn dọc và ngang</a>
    </td>
  </tr>
</table>

Còn có:

- Tối ưu thứ tự lịch trình: nút "Tối ưu thứ tự" gọi lõi Rust với `optimizeOrder = true`. Các phiên giữ đúng giờ, gian hàng được chèn vào khoảng trống sao cho tổng quãng đi ngắn nhất; thẻ Lịch trình hiện đường đi bộ theo tầng, giờ đến dự kiến và cảnh báo trùng phiên. [PlanTab](app/src/main/java/com/nexus/expo/feature/map/sheet/PlanTab.kt) · [Thuật toán Rust](rust/nexus-core/src/itinerary.rs)
- Gian mang thương hiệu nhà triển lãm: logo in trên mái, mái và dải biển hiệu theo màu thương hiệu, tường giữ màu khu. Phóng to thì dưới mã gian hiện tên và lĩnh vực của đơn vị. [LogoStore](app/src/main/java/com/nexus/expo/core/LogoStore.kt)
- Giữ chỗ: ở chế độ khách, mọi thứ lưu trên máy và việc giữ chỗ được mô phỏng; với tài khoản Supabase, máy chủ quyết định còn chỗ hay phải chờ. [Đăng ký và đặt phòng](core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt)
- Nhắc lịch trước phiên đã đăng ký 5, 10, 15 hoặc 30 phút. [Bộ lập lịch nhắc](core/data/src/main/kotlin/com/nexus/expo/data/SessionReminderScheduler.kt)
- Giờ mô phỏng: ngoài ngày sự kiện, kéo thanh giờ để xem trạng thái gian và sân khấu thay đổi. [Đồng hồ triển lãm](app/src/main/java/com/nexus/expo/core/ExpoClock.kt)
- Phần tóm tắt trên bảng kéo thu được thành một dòng bằng nút mũi tên hoặc vuốt xuống, và giữ nguyên như vậy cho tới khi mở lại. Vuốt xuống trên thẻ một địa điểm sẽ đóng thẻ đó. Ở cửa sổ từ mức chiều rộng trung bình trở lên, bảng kéo chỉ hiện phần đầu khi thu gọn. [Màn hình bản đồ](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)
- Ô tìm kiếm mặc định thu thành một viên nhỏ gồm nút Tìm kiếm và giờ triển lãm; nút mũi tên hoặc nút Back thu lại. [Ô tìm kiếm](app/src/main/java/com/nexus/expo/feature/map/MapChrome.kt)
- Tuyến đi không bậc thang, tránh cầu thang và thang cuốn khi lập lịch trình, cùng tùy chọn giảm chuyển động trong Cài đặt. [Thẻ QR và cài đặt](app/src/main/java/com/nexus/expo/feature/profile/BadgeAndSettings.kt)
- Từ Android 13, mục Ngôn ngữ trong cài đặt ứng dụng mở bộ chọn ngôn ngữ của hệ thống. Tên gian và nội dung triển lãm đến từ JSON nên giữ nguyên. [Cấu hình locale](app/build.gradle.kts)
- Chủ đề tối dùng nền và nút tối cho màn hình 3D và mở sẵn ánh sáng ban đêm. [Chủ đề ứng dụng](app/src/main/java/com/nexus/expo/navigation/NexusApp.kt)

<a id="dia-diem"></a>

## Địa điểm

Ứng dụng giúp khách tìm gian hàng, xem phiên nào đang diễn ra, lên lịch tham quan và đặt phòng họp tại một triển lãm công nghệ giả lập ở TP.HCM, diễn ra từ 10 đến 12 tháng 12 năm 2026.

Bản đồ có 278 đối tượng tương tác chia trên hai tầng. Số liệu dưới đây lấy từ mảng `objects` theo `levelId` và `kind`. Sân, lối đi, bồn cây và chi tiết kiến trúc nằm trong mảng `decor` và không tính là đối tượng. [Dữ liệu đóng gói trong APK](app/src/main/assets/venue/nexus_expo_2026.json)

| Tầng | Gian hàng | Pavilion | Hội trường | Sân khấu | Phòng họp | Dịch vụ | Tổng |
|---|---:|---:|---:|---:|---:|---:|---:|
| L1 · Expo Floor | 165 | 15 | 1 | 6 | 0 | 26 | 213 |
| L2 · Summit Level | 36 | 0 | 5 | 0 | 12 | 12 | 65 |

Mặt bằng tầng L1 là một hình lục giác. The Core và vòng Nexus Ring nằm giữa, sáu nhà triển lãm cùng một hình thang xếp quanh như cánh hoa, và giữa hai nhà là một sân thẳng chạy từ vòng ra mép khu đất. Mỗi sân có đúng một việc. Sân phía nam là đường vào: Cổng chính, quảng trường đón khách có quầy đăng ký và quầy gửi đồ, Đại lộ chính với một hàng bồn cây, rồi thang cuốn lên tầng trên ngay chỗ đại lộ gặp vòng Ring. Hai sân phía nam hai bên là khu ăn uống, hai sân phía bắc hai bên là phòng chờ và trạm sạc, sân phía bắc có cổng phụ, điểm thông tin và sơ cứu. Các sân đối xứng qua trục đường vào, nên nửa đông và nửa tây có cùng dịch vụ ở cùng chỗ.

Vị trí các khu có chủ đích. Robotics Works và Game Arena có sân khấu lớn, đông khách nhất nên nằm hai bên đường vào. Các khu cạnh nhau có chủ đề gần nhau: Robotics và Mobility cùng nói về tự hành, Mobility và Green về giao thông sạch, Green và Space về quan sát Trái Đất, Space và Digital Arts cùng có mái vòm trình chiếu, Digital Arts và Game Arena về trải nghiệm tương tác. Green Future và Space Frontier yên tĩnh hơn nên ở phía bắc, xa cổng. Cây xanh chỉ có trong khu vườn của Green Future và hàng bồn cây trên Đại lộ chính. Tầng L2 là mặt sàn của chính vòng Ring, gồm Summit Hall, bốn studio, mười hai phòng họp và trung tâm báo chí, cùng sáu cầu trên không chạy phía trên các sân, mỗi cầu có sáu gian startup.

Vòng Ring lấy ý từ Grand Ring của Expo 2025 Osaka, cách xếp các khu quanh một quảng trường lấy từ Al Wasl Plaza của Expo 2020 Dubai. Bên trong, mỗi khu giữ hình khối riêng: Space Frontier có các mái vòm đứng riêng như Paris Air Show, Robotics Works xếp gian theo lưới như Hannover Messe, Game Arena đặt sân khấu giữa khu như Tokyo Game Show, Digital Arts Gallery có mái vòm trình chiếu theo Ars Electronica, Future Mobility có đường chạy thử theo IAA Mobility, Green Future có sân vườn theo Expo 2020 Dubai. Gian được đánh số từ cửa vào trong, từ trái sang phải, nên R14 luôn ở sâu hơn R07. Mỗi khu ghi nguồn cảm hứng và lý do đặt vị trí trong `ZONE_META`. [Bộ sinh địa điểm](tools/venuegen/generate.py)

<a id="chay"></a>

## Chạy ứng dụng

Muốn chạy thử mà không cần build, tải tệp `NexusExpo-<phiên bản>.apk` ở bản mới nhất trên trang Releases rồi cài lên máy hoặc emulator Android 8.0 trở lên, ABI `arm64-v8a` hoặc `x86_64`. Có thể kéo thả tệp APK vào cửa sổ emulator hoặc chạy `adb install NexusExpo-<phiên bản>.apk`. Đây là bản release đã thu gọn bằng R8, cùng mã nguồn với tag tương ứng. [Bản phát hành mới nhất](https://github.com/vonhatbao2205/NexusExpo/releases/latest)

### Android Studio

Mở thư mục chứa `settings.gradle.kts`, chọn Gradle JDK 21, cài Android SDK Platform 37.0 và Build Tools 37.0.0 trong SDK Manager, rồi Sync Project. Chọn cấu hình `app` và Run trên thiết bị API 26 trở lên, ABI `arm64-v8a` hoặc `x86_64`. Dự án dùng Gradle Wrapper 9.9.2, AGP 9.5.2 với Kotlin tích hợp, `compileSdk = 37` và `targetSdk = 36`. [Cấu hình app](app/build.gradle.kts) · [Phiên bản plugin](gradle/libs.versions.toml) · [Gradle Wrapper](gradle/wrapper/gradle-wrapper.properties) · [SDK dùng trong CI](.github/workflows/android.yml)

> [!TIP]
> Màn hình 3D cần GPU thật. Trên emulator, chọn Graphics là Hardware (hoặc chạy `emulator -gpu host`); với renderer phần mềm SwiftShader, Filament chỉ vẽ ra nền trắng.

### NixOS hoặc Linux x86_64

Từ thư mục gốc, vào dev shell của flake (JDK 21, Android SDK, NDK, emulator, rustup). Lệnh thứ hai tạo `app/build/outputs/apk/debug/app-debug.apk`, lệnh thứ ba cài lên thiết bị hoặc AVD đang chạy. Test JVM và so sánh ảnh Roborazzi chạy được ngay trên máy phát triển. Hai bộ ảnh chuẩn bao gồm các thành phần giao diện, bốn màn hình ứng dụng ở cả hai chủ đề, thẻ vào cổng và năm màn hình ở chiều ngang. [Flake](flake.nix) · [Quy trình build](.github/workflows/android.yml) · [Kiểm thử ảnh](docs/perf/SCREENSHOTS.md)

```sh
nix develop
./gradlew :app:assembleDebug
./gradlew :app:installDebug
./gradlew :core:model:test :core:map-engine:test :core:routing:testDebugUnitTest :core:data:testDebugUnitTest :core:designsystem:testDebugUnitTest :app:testDebugUnitTest
./gradlew :core:designsystem:verifyRoborazziDebug :app:verifyRoborazziDebug
python3 -I app/src/test/verify_vi.py
```

<details>
<summary><b>Đo khởi động và khung hình trên thiết bị</b></summary>
<br>

Kết nối một máy hoặc AVD API 33 trở lên, bắt đầu ở chế độ khách hoặc đã đăng xuất. Trong cùng dev shell, sinh Baseline Profile trước rồi chạy Macrobenchmark để so thời gian khởi động và thời gian dựng khung hình khi cuộn lịch. [Quy trình đo và vị trí kết quả](docs/perf/BENCHMARKS.md) · [Hành trình dùng để sinh profile](baselineprofile/src/main/java/com/nexus/expo/benchmark/ExpoJourney.kt)

```sh
./gradlew --max-workers=1 :app:generateReleaseBaselineProfile
./gradlew --max-workers=1 :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.nexus.expo.benchmark.StartupBenchmark,com.nexus.expo.benchmark.ScrollBenchmark
```

</details>

### Tài khoản và Supabase

Bản build đã kèm URL và khóa publishable của dự án Supabase dùng cho bài này. Có thể đăng nhập ngay bằng tài khoản demo đã xác nhận email:

```text
Email:    demo@nexusexpo.app
Mật khẩu: NexusDemo2026!
```

Nút "Continue as guest" cho phép dùng toàn bộ ứng dụng mà không cần mạng. Để tự tạo tài khoản mới trên dự án này, chủ dự án cần vào Supabase Dashboard, mục Authentication: tắt "Confirm email" (hoặc cấu hình SMTP riêng, vì SMTP mặc định chỉ gửi thư cho thành viên team) và thêm `nexusexpo://auth/callback` vào danh sách Redirect URLs để liên kết xác nhận mở thẳng ứng dụng.

<details>
<summary><b>Dùng một dự án Supabase khác</b></summary>
<br>

Áp dụng các migration theo thứ tự tên tệp rồi nạp seed. Dự án Supabase đang chạy cho bản demo đã áp dụng cả ba migration, kể cả migration ngày 26/11 về quyền gọi hàm và giới hạn đặt phòng. Tính năng chặn mật khẩu đã bị lộ của Supabase Auth chỉ có từ gói Pro, nên dự án demo dùng luật mật khẩu tối thiểu 8 ký tự gồm chữ thường, chữ hoa, chữ số và ký hiệu; màn hình đăng ký kiểm tra đúng các luật này trước khi gửi. [Luật mật khẩu](app/src/main/java/com/nexus/expo/feature/auth/PasswordPolicy.kt) · [Các migration](supabase/migrations) · [SQL ngày 26/11](supabase/migrations/20261126120000_hardening.sql) · [Phạm vi triển khai](docs/agents/TASK_BACKEND_HARDENING.md) · [Seed](supabase/seed/seed.sql)

Thêm hai dòng dưới vào `local.properties` ở thư mục gốc rồi build lại. Shell hook của `nix develop` ghi lại tệp này với `sdk.dir`, nên hãy thêm hai dòng sau khi đã vào shell. [Đọc cấu hình](app/build.gradle.kts) · [Shell hook](flake.nix)

```properties
supabase.url=https://<project-ref>.supabase.co
supabase.key=<publishable-key>
```

</details>

<details>
<summary><b>Sinh lại dữ liệu, mô hình 3D hoặc thư viện native</b></summary>
<br>

Bộ sinh Python đọc danh mục nội dung, dựng hình học hai tầng, nối lối vào với đồ thị đi bộ và ghi lại asset JSON. Script Rust dùng NDK build `libnexus_core.so` cho hai ABI rồi sinh lại bindings bằng UniFFI. Hai tệp `.so` và bindings Kotlin đã được commit, nên build APK không cần cài Rust. [Bộ sinh JSON](tools/venuegen/generate.py) · [Script build Rust](scripts/build-rust.sh) · [Thư viện native](core/routing/src/main/jniLibs) · [Bindings Kotlin](core/routing/src/main/java/uniffi/nexus_core/nexus_core.kt)

```sh
python3 -I tools/venuegen/generate.py
python3 -I tools/supabase/make_seed.py
scripts/build-rust.sh
```

Khi đổi mặt bằng, chạy Blender từ thư mục gốc sau khi sinh JSON. Lệnh dưới xuất lại mô hình được đóng gói trong APK. [Script Blender](tools/venue3d/build_glb.py) · [Mô hình GLB](app/src/main/assets/venue3d/nexus_venue.glb)

```sh
blender -b --factory-startup --python tools/venue3d/build_glb.py -- \
  --venue app/src/main/assets/venue/nexus_expo_2026.json \
  --out app/src/main/assets/venue3d/nexus_venue.glb
```

Chạy lệnh sau để dựng lại ảnh thu nhỏ trên bản đồ cho các pavilion, sân khấu, hội trường và phòng họp từ cùng mô hình 3D.

```sh
blender -b -t 2 --factory-startup --python-exit-code 1 --python tools/venue3d/render_landmarks.py
```

</details>

<a id="kien-truc"></a>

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
    A -.->|"nhận profile khi build"| B[":baselineprofile"]
    E --> M
    D --> M
    D --> R
    R --> M
    V --> M
    V --> S
```

Phần giao diện dùng Jetpack Compose, Material 3 Adaptive và Haze 2.1. Android 13 trở lên dùng AGSL cho cực quang và thẻ vào cổng, các phiên bản cũ dùng dải màu chuyển sắc. Cảnh 3D dùng SceneView và Filament. Module `:baselineprofile` chạy hành trình khách trên `:app` để sinh profile cho bản release. Tệp `app/src/release/generated/baselineProfiles/baseline-prof.txt` do module này sinh ra được commit, để bản release có profile mà không phải chạy lại trên thiết bị. [Thư viện](gradle/libs.versions.toml) · [Shader và phần vẽ dự phòng](core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/theme/Shaders.kt) · [Module đo](baselineprofile/build.gradle.kts) · [Cấu hình nhận profile](app/build.gradle.kts)

| Lớp | Package và trách nhiệm |
|---|---|
| Dữ liệu | `com.nexus.expo.model` định nghĩa địa điểm, người dùng và hợp đồng repository. `com.nexus.expo.data` đọc asset, quản lý Room, DataStore và kết nối Supabase. [Hợp đồng](core/model/src/main/kotlin/com/nexus/expo/model/repository/Repositories.kt) · [Nguồn địa điểm và tùy chọn](core/data/src/main/kotlin/com/nexus/expo/data/VenueAndSettings.kt) |
| Trạng thái | `com.nexus.expo.feature.map` nhận thao tác và phát `MapUiState`. Hilt cấp repository và `RouteEngine` từ `DataModule`, còn `AppModule` cấp cấu hình Supabase từ `BuildConfig`. [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [DataModule](core/data/src/main/kotlin/com/nexus/expo/data/DataModule.kt) · [AppModule](app/src/main/java/com/nexus/expo/di/AppModule.kt) |
| Hiển thị | `com.nexus.expo.mapengine` tính hình học và đối tượng trúng chạm. `com.nexus.expo.feature.map.render` vẽ bằng Compose Canvas. `com.nexus.expo.venue3d` dựng cảnh Filament từ cùng dữ liệu địa điểm. [Engine](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine) · [Canvas](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) · [Cảnh 3D](feature/venue3d/src/main/kotlin/com/nexus/expo/venue3d/Venue3DView.kt) |

<a id="du-lieu"></a>

## Tổ chức dữ liệu

- Địa điểm đóng gói: `Venue` chứa ngày sự kiện, tầng, khu, đối tượng, đơn vị triển lãm, phiên, diễn giả, trang trí, đồ thị `nav` và các khung phòng bận mẫu. Mỗi `VenueObject` có `id` ổn định, `levelId`, `zoneId`, đa giác `footprint` và chiều cao theo mét; `entrance` và `navNodeId` nối gian với lối đi. Phiên trỏ tới phòng qua `objectId` và dùng `day` cùng số phút tính từ nửa đêm. Bộ sinh dùng seed cố định nên chạy lại cho đúng cùng một tệp. [Schema Kotlin](core/model/src/main/kotlin/com/nexus/expo/model/venue/Venue.kt) · [Bộ sinh](tools/venuegen/generate.py) · [Danh mục đầu vào](tools/venuegen/content)
- Logo đơn vị trưng bày: 216 biểu tượng WebP 192 px trong `assets/logos`, do Codex sinh bằng công cụ tạo ảnh theo từng lưới 4×4 rồi cắt ra. `LogoStore` giải mã ngoài main thread, giảm còn 96 px để vẽ lên nóc gian ở mức zoom chi tiết. [LogoStore](app/src/main/java/com/nexus/expo/core/LogoStore.kt) · [Công cụ cắt logo](tools/logos)
- Trên thiết bị: Room v2 giữ sáu bảng của v1 và thêm chỉ mục khi nâng cấp. `LocalAccount` nhận diện chủ bộ nhớ đệm, `SavedPlan` lưu thứ tự điểm dừng, `Favorite` lưu yêu thích, `Seat` lưu đăng ký, `Booking` lưu lịch phòng, `Pending` là hàng đợi bền vững (outbox) cho các thay đổi lịch trình và yêu thích chưa gửi lên máy chủ. Tùy chọn giao diện và nhắc lịch dùng DataStore. [NexusDatabase](core/data/src/main/kotlin/com/nexus/expo/data/NexusDatabase.kt) · [DataStore](core/data/src/main/kotlin/com/nexus/expo/data/VenueAndSettings.kt)
- Trên Supabase: RLS cho phép ai cũng đọc được số chỗ trong `sessions` và giờ phòng bận trong `room_busy_slots`; `profiles`, `registrations`, `plan_items`, `favorites` và `room_bookings` chỉ chủ tài khoản đọc ghi được. Khi đăng ký, trigger khóa hàng của phiên rồi cấp ghế hoặc xếp vào danh sách chờ. Khi hủy một ghế đã xác nhận, người chờ lâu nhất được đôn lên. Trigger đặt phòng ghi khoảng `[bắt đầu, kết thúc)` vào `room_busy_slots`, và ràng buộc loại trừ GiST trên `(room_id, during)` chặn hai khoảng giao nhau của cùng phòng kể cả khi hai yêu cầu tới cùng lúc. [Phiên, tài khoản và RLS](supabase/migrations/20261125120000_nexus_core_schema.sql) · [Đặt phòng](supabase/migrations/20261125123000_room_bookings.sql)

<a id="toa-do"></a>

## Từ tọa độ địa điểm đến điểm chạm

Trong hệ world, `x` hướng đông, `y` hướng nam và `z` hướng lên, đơn vị mét. Gọi `p = (px, py)` là tâm xoay, chung cho mọi tầng (tâm khung bao gộp các tầng), nên một điểm world chiếu ra cùng một điểm scene ở cả hai tầng, `φ` là góc xoay mặt bằng, `θ` là góc nghiêng và `h` là `heightScale`. Ở chế độ 2D cả hai góc bằng 0; khi chuyển xong sang 2.5D, `φ = -14°` và `θ = 52°`. Phép chiếu và phép đảo trên mặt sàn (`z = 0`): [Projection.kt](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Projection.kt)

```text
dx = x − px                         dy = y − py
xr = dx·cosφ − dy·sinφ              yr = dx·sinφ + dy·cosφ
u  = px + xr                        v  = py + yr·cosθ − z·sinθ·h

Từ (u, v) về sàn:
a = u − px                          b = (v − py) / cosθ
x = px + a·cosφ + b·sinφ            y = py − a·sinφ + b·cosφ
```

Camera đổi tọa độ scene `q = (u, v)` sang pixel bằng `screen = q·s + o`, với tỉ lệ `s` và độ dời `o`; phép đảo là `q = (screen − o)/s`. Để zoom quanh tâm hai ngón tay `F`, đặt `s′ = clamp(s·factor, min, max)` và `o′ = F − (F − o)·s′/s`, nhờ vậy điểm scene dưới hai ngón tay đứng yên. Sau mỗi thay đổi, clamp giữ `(C − o)/s` trong khung bao của cảnh, với `C` là tâm phần màn hình không bị thanh tìm kiếm và bảng kéo che. Hệ quả là tâm vùng nhìn thấy luôn nằm trên bản đồ, nên không thể kéo bản đồ ra hẳn khỏi màn hình. Khi bay tới một gian, tâm vùng nhìn đi theo đường thẳng giữa hai khung nhìn, tỉ lệ đổi theo `s(t) = s0·(s1/s0)^t`; với quãng bay dài hơn khoảng một màn hình, tỉ lệ được nhân thêm `1 − h·sin(πt)` để bản đồ lùi ra một chút giữa đường rồi phóng lại. [Camera.kt](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/Camera.kt) · [MapCameraController](app/src/main/java/com/nexus/expo/feature/map/render/MapCameraController.kt)

<a id="hit-testing"></a>

### Hit-testing

Hit-testing dùng đúng hình đang vẽ. `HitTester` đảo camera, đổi dung sai 14 dp sang đơn vị scene rồi lấy ứng viên quanh điểm chạm từ `SpatialGrid`. Với mỗi ứng viên hợp lệ, phép thử chẵn lẻ đếm số lần tia cắt cạnh của mặt trên, các mặt bên đang nhìn thấy và phần chỏm vòm. Nếu nhiều hình cùng chứa điểm, đối tượng có `depth` lớn nhất (gần người xem nhất) thắng. Nếu chạm hụt ra ngoài, engine chọn đối tượng có cạnh gần nhất trong dung sai. Khi đang lọc, chạm ngắn chỉ nhận đối tượng khớp lọc hoặc đối tượng đang chọn, nhấn giữ chỉ nhận đối tượng khớp lọc. [HitTester](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt) · [SpatialGrid](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/SpatialGrid.kt) · [Xử lý cử chỉ](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

Bài kiểm thử chạm 4.170 lần vào trọng tâm mặt trên: 278 đối tượng, 3 mức nghiêng, 5 camera khác nhau. Ở 2D, mỗi lần chạm phải trả về đúng đối tượng; khi nghiêng, chỉ chấp nhận đối tượng khác nếu nó nằm phía trước và hình chiếu của nó thật sự chứa điểm chạm. [VenueCentroidTest](core/map-engine/src/test/kotlin/com/nexus/expo/mapengine/VenueCentroidTest.kt)

<a id="trang-thai"></a>

## Quản lý trạng thái

`MapViewModel` là nguồn trạng thái chung của canvas, bộ lọc và bảng kéo. Chạm một gian đặt `selectedId` và mở thẻ Chi tiết; chạm lại hoặc chạm nền thì bỏ chọn, các gian khác không đổi trạng thái. Chọn một dòng trong bảng kéo sẽ đổi tầng nếu cần và đưa camera tới gian đó. Lịch trình là danh sách chọn nhiều, độc lập với `selectedId`: xóa một dòng trong bảng kéo thì số thứ tự trên bản đồ cập nhật ngay. Khi đổi bộ lọc, gian đang chọn vẫn được giữ và bảng kéo ghi "Not in filter" nếu nó nằm ngoài kết quả. Reset View chỉ đưa camera về khung nhìn toàn tầng, không đụng tới bộ lọc hay lịch trình. `MapSavedState` trong `SavedStateHandle` lưu đối tượng đang chọn, bộ lọc, tầng, chế độ nhìn, thẻ đang mở, việc hiện tuyến, việc thu gọn phần tóm tắt và camera (tâm world và dp/m) để khôi phục sau khi xoay máy. [MapState](app/src/main/java/com/nexus/expo/feature/map/MapState.kt) · [MapViewModel](app/src/main/java/com/nexus/expo/feature/map/MapViewModel.kt) · [Bảng kéo](app/src/main/java/com/nexus/expo/feature/map/sheet/MapSheetContent.kt) · [Khôi phục camera](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt)

Lịch trình và yêu thích ghi vào Room trước nên vẫn dùng được khi mất mạng. Với tài khoản đã đăng nhập, `SyncWorker` gửi các thay đổi trong outbox khi có kết nối rồi đối soát với máy chủ. Đăng ký phiên và đặt phòng thì cần máy chủ xác nhận. Khi ứng dụng ở tiền cảnh, Supabase Realtime đẩy thay đổi số ghế và khung phòng bận về máy. [Ghi cục bộ](core/data/src/main/kotlin/com/nexus/expo/data/SavedRepositories.kt) · [Đồng bộ](core/data/src/main/kotlin/com/nexus/expo/data/SyncWorker.kt) · [Realtime](core/data/src/main/kotlin/com/nexus/expo/data/LiveVenue.kt) · [Đặt chỗ](core/data/src/main/kotlin/com/nexus/expo/data/Reservations.kt)

Một `MapCameraController` sống suốt màn hình bản đồ, và hai bộ nhận cử chỉ được gắn với chính controller đó. Bản trước tạo controller mới cho mỗi tầng nhưng cử chỉ vẫn điều khiển controller của tầng cũ, nên sau khi bấm L1/L2 bản đồ không kéo hay chụm được nữa. Khi đổi tầng, mặt sàn cũ trượt xuống và mờ đi, mặt sàn mới trượt vào trong lúc camera lướt tới khung nhìn tầng mới. "Xem trên bản đồ" từ tab khác chờ camera nhận tầng mới rồi mới bay tới gian, và khi tới nơi gian đó phát một vòng sóng định vị. [MapCameraController](app/src/main/java/com/nexus/expo/feature/map/render/MapCameraController.kt) · [Cử chỉ và các lớp vẽ](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt)

<a id="hieu-nang"></a>

## Tối ưu hiệu năng

Các lớp vẽ của bản đồ được mô tả ở mục [Một Canvas cho toàn bộ sơ đồ](#mot-canvas). Những điểm còn lại:

- `ProjectedScene` tính sẵn các mặt khi tầng, phép chiếu, độ nâng hoặc chiều cao hiển thị thay đổi; khi kéo và zoom, hình học giữ nguyên và chỉ phép biến đổi camera đổi.
- `PathPool` tái dùng các đối tượng `Path`, `MapRenderModel` tính sẵn màu từng đối tượng, `MapLabels` đo chữ một lần cho cả tầng, nét vẽ chỉ tạo lại khi đổi mức zoom.
- Lớp nền được ghi một lần thành display list theo tọa độ scene (`GraphicsLayer`) và chỉ ghi lại khi nội dung đổi hoặc khi zoom sang nấc mới; gian đang chọn được ghi riêng nên lúc gian nâng lên chỉ phần đó ghi lại.
- Khi zoom đứng yên, các bản ghi được render vào một texture bằng độ phân giải màn hình, phủ khung nhìn và thêm một khoảng lề, nên khi kéo chỉ còn dịch texture đó. Khi có gian đang chọn, cảnh được tách thành hai texture, phía sau và phía trước gian đó, còn gian đang chọn được vẽ trực tiếp ở giữa.
- Bóng mềm được raster sẵn thành một bitmap alpha ở luồng nền.
- Ban đêm lộ trình có thêm một lớp phát sáng: Android 13 trở lên tô bằng shader AGSL, Android 12 làm mờ bằng `RenderEffect`, máy cũ hơn dùng nét rộng.
- Thanh tìm kiếm và các nút nổi là kính mờ (Haze) khi bản đồ đứng yên, và tạm dùng nền đặc khi bản đồ đang chuyển động để không phải làm mờ lại bản đồ mỗi khung hình.
- Việc lập tuyến chạy trên `Dispatchers.Default`, logo được giải mã trên `Dispatchers.IO`, còn engine 3D chỉ tồn tại trong màn hình 3D.

Đo bằng `dumpsys gfxinfo` trên điện thoại vivo V2338A (Android 16, bản release) khi kéo bản đồ ở mức chi tiết: sau đợt nâng cấp hình ảnh v3, trung vị 11 ms một khung và 1,9 % khung giật, so với 23 ms và 20 % trước đợt đó. Khi gộp bản đồ về một `Canvas()` ở bản 2.1.5, một script điều khiển qua `adb` chạy cùng chuỗi thao tác trên 2.1.4 và 2.1.5 xen kẽ nhau (7 vòng mỗi bản, đổi tầng 3 vòng) và đọc `framestats` của từng khung:

| Thao tác | 2.1.4 | 2.1.5 |
|---|---|---|
| Kéo bản đồ ở mức chi tiết | 10 ms, p99 28 ms, 0,9 % giật | 9 ms, p99 26 ms, 0,8 % giật |
| Kéo ban đêm, có tuyến phát sáng | 13 ms, p99 44 ms, 1,7 % giật | 13 ms, p99 31 ms, 1,1 % giật |
| Chọn và bỏ chọn gian | 11 ms, p90 69 ms, 19 % giật | 14 ms, p90 32 ms, 6,7 % giật |
| Đổi tầng L1 và L2 qua lại | 30 ms, p90 133 ms, 64 % giật | 14 ms, p90 109 ms, 38 % giật |

Số đầu mỗi ô là trung vị thời gian một khung, "giật" là tỷ lệ khung trễ hạn theo `gfxinfo`. Ghi lệnh vẽ trên luồng UI mất khoảng 0,4 ms một khung ở cả hai bản. Khi chọn gian, bản 2.1.5 vẽ được nhiều hơn khoảng 25 % số khung trong cùng thời gian, nên trung vị cao hơn một chút nhưng ít khung giật hơn nhiều. Đổi tầng nhanh hơn vì tầng cũ giữ bản ghi và mờ dần từ texture của nó; vẫn còn khung chậm vì tầng mới phải vẽ đầy đủ trong lúc camera zoom. Lúc đứng yên, phần việc của ứng dụng ở hai bản như nhau; tổng thời gian khung khi đó thay đổi theo cách hệ thống điều nhịp màn hình (60 hoặc 120 Hz) ngay trong cùng một bản, nên không dùng để so. [Chuỗi dựng hình và bảng mức chi tiết](docs/ARCHITECTURE.md) · [Các lớp vẽ](app/src/main/java/com/nexus/expo/feature/map/render/MapDrawing.kt) · [MapScreen](app/src/main/java/com/nexus/expo/feature/map/MapScreen.kt) · [Script đo](tools/perf/map_frames.py)

Trong bản debug, JankStats ghi thời lượng khung hình bị giật vào Logcat với nhãn `NexusJank` khi ứng dụng đang hiển thị. Trên đồ thị dùng trong lần đo JVM, việc tái sử dụng bộ nhớ cho hàng đợi ưu tiên của bộ định tuyến Kotlin giảm trung vị thời gian tính lịch trình 10 điểm từ 385,668 µs xuống 204,808 µs. Báo cáo ghi rõ phiên bản dữ liệu và cách lặp phép đo. [JankReporter](app/src/main/java/com/nexus/expo/core/JankReporter.kt) · [Kết quả định tuyến và kiểm tra R8](docs/perf/FINDINGS.md) · [Báo cáo độ ổn định của Compose](docs/perf/COMPOSE_STABILITY.md)

Máy phát triển có 15 GB RAM dùng chung cho IDE, emulator và các agent, nên Gradle giới hạn heap 2 GB, Kotlin daemon 1.536 MB, tối đa 4 worker, dùng Serial GC và cho daemon nghỉ sau 15 phút không hoạt động. [gradle.properties](gradle.properties)

<a id="nhat-ky-ai"></a>

## Nhật ký sử dụng AI Agent

Claude Code (Anthropic, mô hình Claude Opus 5.5) là agent chính: phân tích đề, chọn kiến trúc, viết phần lớn ứng dụng, ghép phần việc của các agent khác và chạy thử trên emulator. Các agent OpenAI Codex CLI (mô hình `gpt-6.2-astra`) nhận những phần việc tách riêng, mỗi phần có một brief trong [docs/agents](docs/agents); từ đợt v2, mỗi agent Codex làm trong một worktree riêng do Orca tạo. Claude Code còn dùng Mobbin, Supabase và Blender qua MCP. Dự án có 6 phiên Claude Code và 25 phiên Codex, mỗi phiên ghi thời gian, yêu cầu và kết quả trong nhật ký đầy đủ.

| Nhiệm vụ giao cho agent | Agent | Mã được sinh hoặc sửa |
|---|---|---|
| Kiến trúc module, engine hình học, bản đồ Compose, bảng kéo, các màn hình, màn hình 3D | Claude Code | [map-engine](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine) · [feature/map](app/src/main/java/com/nexus/expo/feature/map) · [venue3d](feature/venue3d) |
| Lõi định tuyến Rust và bindings UniFFI | Codex | [rust/nexus-core](rust/nexus-core) · [core/routing](core/routing/src) |
| Danh mục nội dung; `:core:data` với Room, DataStore, Supabase, đồng bộ và nhắc lịch | Codex | [content](tools/venuegen/content) · [core/data](core/data/src/main/kotlin/com/nexus/expo/data) |
| Test engine và dữ liệu, seed SQL, CI | Codex | [test engine](core/map-engine/src/test) · [CI](.github/workflows/android.yml) |
| Bản dịch tiếng Việt, test ViewModel, 216 logo đơn vị | Codex | [values-vi](app/src/main/res/values-vi/strings.xml) · [MapViewModelTest](app/src/test/java/com/nexus/expo/feature/map/MapViewModelTest.kt) · [logos](app/src/main/assets/logos) |
| Đợt v2: bảo mật backend, đo hiệu năng bản release, khởi động, ảnh chuẩn Roborazzi | Codex | [migration](supabase/migrations/20261126120000_hardening.sql) · [baselineprofile](baselineprofile) · [ảnh chuẩn](docs/perf/SCREENSHOTS.md) |
| Đợt v3: sàn và ánh sáng, ảnh địa danh, hình khối công trình; Claude Code ghép và tối ưu | 3 agent Codex, Claude Code | [ZoneFloors](app/src/main/java/com/nexus/expo/feature/map/render/ZoneFloors.kt) · [LandmarkMarkers](app/src/main/java/com/nexus/expo/feature/map/render/LandmarkMarkers.kt) · [BuildingFaces](core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/BuildingFaces.kt) |
| Video showcase, README này, sửa lỗi ô tìm kiếm, gộp bản đồ về một `Canvas()` | Claude Code | [tools/showcase](tools/showcase/README.md) · [QueryField](core/designsystem/src/main/kotlin/com/nexus/expo/designsystem/component/QueryField.kt) · [VenueCanvas](app/src/main/java/com/nexus/expo/feature/map/render/VenueCanvas.kt) |

Kết quả của AI có lỗi, và phần lớn được bắt bằng test, bằng cách đo hoặc khi sinh viên dùng thử:

- Chú thích giới hạn kéo bản đồ ghi sai bất biến. Test kéo tới bốn góc của agent kiểm thử thất bại; chú thích và test được sửa theo bất biến đúng (tâm vùng nhìn thấy luôn nằm trên bản đồ).
- Nút "Tối ưu thứ tự" không đổi gì vì bản đồ luôn gọi bộ định tuyến với `optimizeOrder = false`. Agent tài liệu phát hiện khi đọc mã.
- Sau khi ghép đợt v3, bản đồ trên điện thoại mất 46 đến 53 ms mỗi khung. Đo bằng `dumpsys gfxinfo`, tối ưu lại các lớp vẽ, còn trung vị 11 ms.
- AI chỉ kiểm tra màn hình ngang bằng ảnh dựng ở 891 × 411 dp. Sinh viên xoay điện thoại (800 × 360 dp) và phát hiện bản đồ đè thanh điều hướng, nút chồng nhau, thẻ QR bị cắt; các lỗi được sửa ở 2.1.1 và 2.1.2.
- Ô tìm kiếm làm con trỏ nhảy về cuối khi đang gõ, phát hiện lúc quay video; sửa ở 2.1.3 kèm 4 test.
- Link quên mật khẩu đăng nhập nhưng không cho đặt mật khẩu mới; sửa ở 2.1.4 và thử trọn luồng với Supabase thật. Một test khôi phục trạng thái bản đồ thỉnh thoảng lỗi trên CI vì ViewModel ghi `SavedStateHandle` bất đồng bộ; 2.1.4 ghi ngay khi trạng thái đổi.

Sinh viên tự kiểm tra trên điện thoại vivo V2338A (Android 16) mọi chức năng đề yêu cầu, cả khi xoay ngang, và đối chiếu một lượt đăng ký phiên với dữ liệu Supabase: phiên WS-3113 tăng từ 61 lên 62 trên 80 ghế, kèm dòng tương ứng trong bảng `registrations`. Những kết quả AI bị thay: logo ứng dụng dùng mẫu chữ N của sinh viên thay cho các concept do AI vẽ; luật mật khẩu tối thiểu thay cho tính năng chặn mật khẩu bị lộ chỉ có ở gói Pro; video được dựng lại theo góp ý của sinh viên về giọng đọc, cách trình bày, nhạc nền và cảnh 3D bị nhấp nháy.

[Nhật ký sử dụng AI Agent đầy đủ](docs/AI_USAGE.md): từng phiên, phân công, lỗi và cách xử lý, các lần kiểm tra đã chạy, phần kiểm tra của sinh viên.
