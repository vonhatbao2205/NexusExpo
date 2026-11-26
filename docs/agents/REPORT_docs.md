# Báo cáo tài liệu v2

| Tệp | Mục đã cập nhật |
|---|---|
| [README](../../README.md) | Thêm mục Giao diện v2, lệnh kiểm thử JVM và Roborazzi, lệnh sinh Baseline Profile và chạy Macrobenchmark. Bổ sung lệnh Blender, module đo trong sơ đồ, phiên bản Room và tình trạng migration Supabase trên dự án demo. |
| [Kiến trúc](../ARCHITECTURE.md) | Mô tả cách các màn hình dùng chủ đề và thành phần chung, cách thanh tab và bản đồ lấy nền kính, quy tắc chuyển động và đường đi từ JSON đến cảnh 3D. Cập nhật cách đọc dữ liệu lúc khởi động và xử lý lỗi. |
| [Nhật ký AI](../AI_USAGE.md) | Bổ sung phân công v2, quyết định từ bản đánh giá công nghệ, các lỗi khi tích hợp và kết quả kiểm thử do từng agent ghi nhận. Đã đối chiếu phần tự kiểm tra của sinh viên với bản trong Git. |

## Kiểm tra

Đã chạy `python3 -I app/src/test/verify_vi.py` và dùng Python kiểm tra đích của từng liên kết tương đối trong bốn tệp tài liệu, kể cả liên kết tới tiêu đề Markdown. Các lệnh Gradle và Blender trong README được đối chiếu với cấu hình và hướng dẫn của dự án. Lượt tài liệu này không chạy build Android hay đo hiệu năng trên thiết bị. [Script kiểm tra tiếng Việt](../../app/src/test/verify_vi.py) · [Lệnh build và kiểm thử](../../README.md#chạy-ứng-dụng)

```text
308 Vietnamese strings verified. All keys and placeholders match.
242 relative links checked in 4 files (6 heading links), 0 errors.
```
