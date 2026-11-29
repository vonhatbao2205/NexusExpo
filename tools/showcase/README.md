# Video showcase

Video giới thiệu NEXUS EXPO, 2560×1440, 60 fps, dài 4 phút 48 giây. Mọi cảnh quay là ứng dụng thật chạy trên Android Emulator, không dựng lại giao diện. Thư mục này chứa đủ công cụ để quay lại footage, tạo lại âm thanh và render lại video.

## Quay footage

Emulator `nexus36` (Pixel 7, 1080×2400) chạy với GPU thật và cổng gRPC mở:

```sh
emulator -avd nexus36 -no-window -gpu host -grpc 8554 -no-snapshot-save
adb root
```

- `capture/touchplay.c` ghi thẳng sự kiện chạm đa điểm vào `/dev/input/event2` của emulator theo một timeline, đúng tới mili giây. Biên dịch bằng clang của NDK (`x86_64-linux-android30-clang -O2 -static`) rồi đẩy lên `/data/local/tmp`.
- `capture/gestures.py` dựng timeline cử chỉ: kéo theo đường cong có gia tốc mềm, pinch quanh một tâm, chạm, nhấn giữ, gõ phím trên bàn phím ảo. Tọa độ màn hình được đổi sang tọa độ panel khi máy xoay ngang.
- `capture/grab.py` lấy từng khung hình qua gRPC `streamScreenshot`, đặt khung theo dấu thời gian của emulator nên giữ đủ nhịp 60 Hz của app, rồi nén bằng NVENC. Khung ngang được xoay về hướng panel, video dựng sẽ xoay cả điện thoại.
- `capture/director.py` quay một cảnh: chạy `grab.py`, phát timeline chạm, rồi ghi file `.touches.json` đặt mọi cú chạm lên đồng hồ của video. Remotion dùng file này để vẽ ngón tay và để camera bám theo thao tác.
- `capture/phys.py` điều khiển mô hình vật lý của emulator: xoay dọc/ngang và nghiêng máy cho thẻ hologram.
- `capture/shots.py` là danh sách 26 cảnh. Mỗi cảnh khởi động lại app để bắt đầu từ trạng thái sạch.

```sh
export EMU_GRPC_GEN=<thư mục stub gRPC> GRAB_PY=<python có grpcio, numpy> TAKES_DIR=<thư mục ra>
$GRAB_PY capture/shots.py pan pinch select hit clock legend search search2 filters sheet plan plan2 reset rotate
```

Stub gRPC sinh từ `emulator/lib/emulator_controller.proto` của Android SDK bằng `grpc_tools.protoc`.

## Âm thanh

- Lời thuyết minh: `audio/vo_script.json`, đọc bằng OmniVoice (engine mặc định của VoiceStudio). Tạo một giọng nam bằng chế độ voice design, rồi clone giọng đó cho từng câu để các câu cùng một giọng. Mỗi câu được nhận dạng lại bằng Whisper large-v3-turbo để kiểm tra phát âm, chọn bản đúng nhất, cắt khoảng lặng và chuẩn hóa về -16 LUFS.
- Nhạc nền: ACE-Step 1.5 (bản turbo, INT8, chế độ không lời), 116 BPM. Video căn các điểm chuyển cảnh theo phách của bài.
- Hiệu ứng âm thanh: `audio/make_sfx.py` tổng hợp whoosh, tiếng chạm, gõ phím, riser, impact, lấp lánh bằng numpy và pedalboard.

## Cảnh mở đầu 3D

`blender/opener.py` nhập đúng mô hình `nexus_venue.glb` của app, dựng ánh sáng chạng vạng rồi render một cú bay camera 9 giây bằng EEVEE.

```sh
__NV_PRIME_RENDER_OFFLOAD=1 __GLX_VENDOR_LIBRARY_NAME=nvidia \
blender -b --factory-startup --python tools/showcase/blender/opener.py -- \
  --out /tmp/opener/f_ --res 2560x1440 --frames 1-540 --samples 24
ffmpeg -framerate 60 -i /tmp/opener/f_%04d.png -c:v libx264 -crf 14 -pix_fmt yuv420p video/public/blender/opener.mp4
```

Trên laptop có hai GPU, các biến `__NV_PRIME_RENDER_OFFLOAD` bắt EEVEE chạy trên NVIDIA (khoảng 6 giây một khung thay vì 90 giây trên GPU tích hợp).

## Dựng bằng Remotion

`video/` là project Remotion. `src/timeline.ts` giữ mốc thời gian của các phần và lời đọc. `src/scenes/Requirements.tsx` là phần trình bày tám yêu cầu của đề trên một điện thoại liên tục; camera ảo trong `src/components/follow.ts` bám theo ngón tay từ dữ liệu chạm đã ghi. Footage, nhạc và giọng đọc nằm trong `video/public/` và không đưa lên Git.

```sh
cd video
npm install
npx remotion studio            # xem và chỉnh
npx remotion render Showcase out/showcase.mp4 --props='{"hasRender":true}'
```

Trên NixOS, Chrome headless của Remotion cần `nspr`, `nss` và `expat` trong `LD_LIBRARY_PATH`.
