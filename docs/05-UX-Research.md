# 05 — Nghiên cứu UX: bộ duyệt căn hộ (tầng → thẻ căn hộ → ngăn chi tiết)

> Ghi chú thiết kế cho màn **Cư dân & Cư trú › Theo tầng & căn hộ** và **Phương tiện & Tiện ích › Phương tiện** (bản sửa đổi 2026-12-02).
> Mã nguồn: `FrontEnd/js/explorer.js`, `FrontEnd/js/icons.js`, CSS khối "Bộ duyệt căn hộ" trong `FrontEnd/css/style.css`.

## 1. Vấn đề của bản cũ
Danh sách thả nổi mọi tầng (30 khối thu gọn × nhiều căn) buộc người dùng cuộn dài, không thấy toàn cảnh một tầng, không thấy căn trống, và phải mở từng căn để xem người/xe.

## 2. Tham khảo bên ngoài
| Mẫu | Nguồn | Áp dụng |
|---|---|---|
| Sơ đồ tầng / lưới căn với màu theo trạng thái trống–có người | Biznsbook REMS *Unit Availability* — https://biznsbook.com/how-to-monitor-property-availability/ ; PG Master *Live Bed Vacancy Matrix* — https://www.pgmaster.in/features/live-bed-vacancy-matrix | Thẻ căn hộ có dải màu trạng thái (xanh = đang ở, xanh dương = cho thuê, xám = trống), căn trống bị làm xám |
| Bộ duyệt căn: cột tầng, đếm số lượng, tìm kiếm, panel bên phải, Esc để đóng | Nana UI *Unit Map* — https://design.nanatec.co.ke/components/unit-map/ ; My Apt Manage *visual building view* — https://www.myaptmanage.com/blog/see-your-whole-building-visual-view-floors-flats-shops-garages | Chip chọn tầng (có thanh tỷ lệ căn đang dùng), tìm kiếm toàn tòa nhà, ngăn chi tiết đóng bằng Esc/nút ✕ |
| Master–detail drawer: không làm dịch chuyển danh sách, có đánh dấu mục đang chọn, Esc / bấm ngoài / nút đóng, trả focus | llamapress *Master–Detail Drawer* — https://llamapress.ai/patterns/master-detail-drawer.md ; PatternFly *Primary-detail* — https://www.patternfly.org/patterns/primary-detail/design-guidelines/ ; UL Design System *Drawers* — https://designsystem.ul.com/components-v2/drawers/ | Ngăn chi tiết rộng 400 px bên phải, thẻ đang chọn được tô viền, focus chuyển vào ngăn và trả lại thẻ khi đóng; dưới 1000 px ngăn trở thành lớp phủ toàn chiều cao |
| Chú giải màu đồng thời là bộ lọc | các mẫu vacancy matrix ở trên | Bộ lọc phân đoạn *Tất cả / Đang ở / Cho thuê / Trống* kèm số đếm |

## 3. Quyết định
- **Một thành phần dùng chung** cho hai màn (`mode = people | vehicles`): cùng chip tầng, cùng thẻ, cùng ngăn chi tiết; chỉ khác phần nào nổi bật/đứng trước (thành viên hay phương tiện).
- **Tất cả căn của tầng luôn hiển thị** (căn trống xám, nét đứt) để người dùng thấy toàn cảnh; bộ lọc trạng thái, ô tìm kiếm (không phân biệt dấu: số căn, chủ hộ, thành viên, biển số) và tùy chọn *Chỉ căn có xe*.
- **Hành động nằm trong ngăn chi tiết**: thêm/kết thúc cư trú, đăng ký/sửa/hủy xe (BQL vẫn thêm–xóa xe thay cư dân), cấp tài khoản / cấp lại mật khẩu.
- **Biểu tượng**: bộ SVG nội tuyến kiểu Lucide (ISC) thay emoji để đồng nhất nét, kích thước và màu theo `currentColor`.
- Chưa làm (có thể bổ sung sau): lưu căn đang mở vào URL (`#people?canHoId=…` đã được đọc nhưng chưa được ghi lại), điều hướng bàn phím bằng phím mũi tên giữa các thẻ.
