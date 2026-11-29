/**
 * Master timeline of the showcase, in seconds. Music: c3 at 116 BPM, beat 1 of each bar at 0.036 + n·2.069 s,
 * the groove enters at bar 8 (16.6 s), which is when the phone appears.
 */
export const TOTAL = 288;

export const BAR = (60 / 116) * 4;
export const bar = (n: number) => 0.036 + n * BAR;

export type Vo = { id: string; at: number; text: string };

export const VO: Vo[] = [
  { id: "v01", at: 10.2, text: "Nexus Expo là bản đồ tương tác của một triển lãm công nghệ ba ngày ở Thủ Thiêm, gồm hai tầng và hai trăm bảy mươi tám đối tượng." },
  { id: "v02", at: 19.4, text: "Cả hai tầng được vẽ trên một Canvas duy nhất, không gian nào là một Button hay View riêng. Mỗi khu có màu, lối đi và nhãn riêng, nên ở mức zoom mặc định đã nhận ra được bố cục." },
  { id: "v03", at: 31.4, text: "Kéo một ngón tay để di chuyển sơ đồ." },
  { id: "v04", at: 36.3, text: "Phạm vi kéo có giới hạn: dù kéo mạnh, tâm khung nhìn vẫn nằm trên bản đồ, nên sơ đồ không trôi hẳn khỏi màn hình." },
  { id: "v05", at: 44.6, text: "Chụm hai ngón để phóng to và thu nhỏ. Điểm nằm giữa hai ngón tay đứng yên trong suốt cử chỉ." },
  { id: "v06", at: 50.4, text: "Tỷ lệ được giới hạn ở cả hai đầu. Khi phóng gần, mỗi gian hiện logo, tên đơn vị và lĩnh vực trưng bày." },
  { id: "v07", at: 59.0, text: "Chạm vào một gian để chọn: gian nâng lên, viền xanh và hiện ghim tên. Chạm lại để bỏ chọn, gian trở về đúng trạng thái cũ, các gian khác không đổi." },
  { id: "v08", at: 69.4, text: "Sau khi kéo và phóng to, chạm sát mép vẫn trúng đúng đối tượng. Mỗi điểm chạm được đổi từ tọa độ màn hình sang tọa độ bản đồ, có tính đến tỷ lệ và độ dời của camera." },
  { id: "v10a", at: 81.4, text: "Kéo đồng hồ mô phỏng, trạng thái thay đổi theo giờ." },
  { id: "v10b", at: 88.9, text: "Bảng chú giải giải thích mọi màu và ký hiệu, mở ra mà không che khuất bản đồ." },
  { id: "v09", at: 93.4, text: "Mỗi đối tượng có nhiều trạng thái: còn chỗ, sắp đầy với viền vàng, hết chỗ gạch chéo, và tạm đóng nét đứt." },
  { id: "v11", at: 99.6, text: "Tìm theo mã gian, tên đơn vị hay sản phẩm. Đối tượng không khớp được làm mờ, số kết quả hiện ngay trên ô tìm kiếm. Chạm một kết quả, camera bay tới đúng gian." },
  { id: "v12", at: 108.6, text: "Bộ lọc theo khu, loại và trạng thái có thể kết hợp với nhau. Điều kiện đang áp dụng luôn hiển thị, xóa một chạm là trở về đầy đủ. Khi không có kết quả, ứng dụng báo rõ ràng." },
  { id: "v13", at: 122.0, text: "Bottom Sheet thu gọn hiển thị tóm tắt: mã, tên và trạng thái của đối tượng đang chọn. Kéo lên để xem chi tiết, nội dung cuộn được và vẫn chừa lại bản đồ." },
  { id: "v14a", at: 130.4, text: "Nhấn giữ một gian để thêm vào lịch trình, số thứ tự hiện ngay trên Canvas." },
  { id: "v14c", at: 137.7, text: "Xóa một dòng, bản đồ cập nhật tức thì." },
  { id: "v14b", at: 139.9, text: "Chọn một dòng trong danh sách, camera định vị đúng gian." },
  { id: "v15", at: 145.4, text: "Reset View đưa camera về vị trí và tỷ lệ mặc định bằng một chuyển động mượt, giữ nguyên bộ lọc và đối tượng đang chọn." },
  { id: "v16", at: 155.4, text: "Xoay ngang thiết bị: đối tượng đang chọn, bộ lọc, lịch trình và cả góc nhìn camera đều được giữ nguyên. Giao diện chuyển sang bố cục ngang." },
  { id: "v18", at: 172.6, text: "Chuyển giữa mặt bằng hai chiều và mô hình hai phẩy năm chiều. Đổi tầng với hiệu ứng trượt. Tầng trên là Summit Level, với hội trường và mười hai phòng họp." },
  { id: "v19", at: 193.6, text: "Lịch trình tính đường đi bộ qua từng tầng. Nút Tối ưu thứ tự gọi lõi Rust, giữ đúng giờ các phiên và rút ngắn quãng đường." },
  { id: "v20", at: 201.8, text: "Sau mười tám giờ ba mươi, hoặc khi bật chủ đề tối, bản đồ chuyển sang bảng màu đêm và tuyến đường phát sáng. Mô hình ba chiều dựng bằng Filament, xoay được và tách được hai tầng." },
  { id: "v21", at: 216.2, text: "Lịch chương trình theo từng giờ, đăng ký phiên hoặc vào danh sách chờ. Danh bạ hai trăm mười sáu đơn vị, lọc theo khu và tìm nhanh bằng dải chữ cái." },
  { id: "v22", at: 229.6, text: "Thẻ vào cổng có dải màu hologram đổi theo độ nghiêng điện thoại. Mã QR nằm trên lớp hiệu ứng nên vẫn dễ quét." },
  { id: "v23", at: 239.4, text: "Lịch trình và đăng ký đồng bộ qua Supabase. Giao diện có tiếng Anh và tiếng Việt, chủ đề sáng và tối." },
  { id: "v24", at: 256.2, text: "Bên dưới, dữ liệu, trạng thái và lớp vẽ được tách riêng. Hơn bốn nghìn lần chạm được kiểm thử tự động. Trên điện thoại thật, mỗi khung hình khi kéo bản đồ mất trung vị mười một mili giây." },
  { id: "v25", at: 272.4, text: "Nexus Expo. Cảm ơn thầy cô và các bạn đã theo dõi." },
];

/** Section boundaries (seconds). */
export const T = {
  opener: [0, 9.2],
  logo: [9.2, 16.6],
  overview: [16.6, 30.5],
  pan: [30.5, 44.0],
  pinch: [44.0, 58.0],
  select: [58.0, 80.0],
  states: [80.0, 98.6],
  search: [98.6, 121.4],
  sheet: [121.4, 144.6],
  reset: [144.6, 153.8],
  rotate: [153.8, 165.8],
  bridge: [165.8, 170.0],
  views: [170.0, 192.6],
  plan: [192.6, 201.0],
  night: [201.0, 215.4],
  lists: [215.4, 228.6],
  badge: [228.6, 238.6],
  account: [238.6, 247.4],
  wall: [247.4, 255.2],
  tech: [255.2, 270.6],
  outro: [270.6, TOTAL],
} as const;
