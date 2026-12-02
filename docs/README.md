# Bộ hồ sơ Kỹ thuật phần mềm — BlueMoon

Tài liệu này là bộ hồ sơ **Kỹ thuật phần mềm (IT4082 / IT3180)** của đồ án **Hệ thống quản lý chung cư BlueMoon**. Mọi số liệu, tên bảng/cột, endpoint và kết quả kiểm thử trong bộ hồ sơ đều được đối chiếu với mã nguồn hiện tại trên nhánh `feat/rebuild-clean` (commit triển khai `df8f73b`) và với kết quả chạy thật trên Docker Desktop (máy HH315).

| Thành phần đã triển khai | Công nghệ thực tế |
|---|---|
| Backend | Java 25 LTS · Spring Boot 3.5.16 · Spring Security + JWT · Spring Data JPA · Flyway · springdoc-openapi 2.8.17 · Apache POI 5.4.1 |
| Cơ sở dữ liệu | MySQL 8.0 (utf8mb4, 13 bảng, thời điểm lưu UTC), Hibernate `ddl-auto=validate` |
| Frontend | HTML5 · CSS3 · JavaScript ES6 thuần (không React/Node), Nginx 1.27 |
| Triển khai / kiểm thử | Docker Compose (3 container) · JUnit 5 + MockMvc (H2 chế độ MySQL) · GitHub Actions CI |

> Đề bài gốc gợi ý stack Java (Spring Boot) + ReactJS + MySQL. Nhóm đã thống nhất triển khai **HTML/CSS/JS thuần + Nginx** thay cho React để gói gọn frontend tĩnh trong Docker, vẫn giữ Spring Boot 3 + MySQL 8 đúng yêu cầu phần máy chủ.

---

## 1. Mục lục bộ hồ sơ

| STT | Tài liệu | Nội dung chính | Đường dẫn |
|---:|---|---|---|
| 1 | **SRS** — Software Requirements Specification (IEEE 830) | Phạm vi, tác nhân, biểu phí, yêu cầu chức năng V1+V2, NFR, Use Case (Mermaid), đặc tả Use Case, ma trận truy vết (RTM) | [01-SRS.md](01-SRS.md) |
| 2 | **SDD** — Software Design Document | Kiến trúc 3 lớp, sơ đồ triển khai Docker, ERD 13 bảng, Class Diagram, 3 Sequence Diagram, Activity thu phí tháng, bảng REST API, cấu trúc Frontend | [02-SDD.md](02-SDD.md) |
| 3 | **Test Plan & Test Report** | Kế hoạch kiểm thử, 88 test JUnit 5 (11 lớp, 88/88 PASS), Smoke Test Docker Desktop HH315, ma trận phủ yêu cầu | [03-Test-Plan-and-Report.md](03-Test-Plan-and-Report.md) |
| 4 | **Quy trình nhóm & kịch bản Demo** | Branching, PR, cổng CI, quy ước commit, bảo mật `.env`, xoay secret cũ trên `main`, kịch bản demo 10 phút | [04-Team-Workflow-and-Demo.md](04-Team-Workflow-and-Demo.md) |
| 5 | **CI** — GitHub Actions | Job `backend-test` (`mvn -B test`, JDK 25 Temurin) và job `docker-validate` (`docker compose --env-file .env.example config`) | [../.github/workflows/ci.yml](../.github/workflows/ci.yml) |

Hướng dẫn chạy hệ thống, tài khoản demo và lược đồ thư mục nằm ở [README gốc](../README.md).

---

## 2. Cách xem sơ đồ Mermaid

Các sơ đồ UML trong bộ hồ sơ được viết bằng **Mermaid** (không dùng file ảnh rời), để GitHub, VS Code và báo cáo Markdown đều render được.

```mermaid
flowchart LR
  A[Mở file .md] --> B{Công cụ xem}
  B --> C[GitHub / GitLab]
  B --> D[VS Code + Markdown Preview]
  B --> E[Xuất PDF qua Mermaid]
```

**Cách xem:**

1. **Trên GitHub:** mở file `.md` — GitHub tự vẽ các khối mã đánh dấu là Mermaid.
2. **Trên VS Code / Cursor:** cài sẵn hỗ trợ Markdown; mở Preview (`Ctrl+Shift+V`). Nếu sơ đồ chưa hiện, dùng extension “Markdown Preview Mermaid Support”.
3. **Khi in/nộp PDF:** xuất Markdown sang PDF bằng công cụ hỗ trợ Mermaid (ví dụ VS Code “Markdown PDF”, hoặc [Mermaid Live Editor](https://mermaid.live) dán từng sơ đồ rồi tải SVG/PNG).
4. **Khi sửa sơ đồ:** chỉnh trực tiếp trong file; không vẽ lại bằng tay để tránh lệch với mã nguồn.

**Quy ước giữ sơ đồ khớp code:** nếu đổi tên bảng, cột, endpoint, enum trạng thái hoặc số test, phải cập nhật đồng thời SRS/SDD/Test Report và README.

---

## 3. Checklist nộp bài cuối kỳ cho nhóm

Dùng danh sách này trước buổi bảo vệ (tuần 14–17 theo đề cương IT4082). Đánh dấu khi đã kiểm tra trên máy chạy Docker.

### Sản phẩm chạy được

- [ ] Docker Desktop đang chạy; `docker compose up --build -d` rồi `docker compose ps` thấy `bluemoon-mysql`, `bluemoon-backend`, `bluemoon-frontend` đều `healthy`.
- [ ] Mở được [http://localhost:3000](http://localhost:3000) và [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html).
- [ ] Đăng nhập `admin` / `Admin@123` và cư dân `1205` / `Cudan@123` (tên đăng nhập = số căn) thành công.
- [ ] Trang Tổng quan hiện số liệu thật (không phải số giả): 214 căn, cư dân, hóa đơn, tỷ lệ thu.
- [ ] Phân quyền: cư dân không vào được `/api/admin/**` (HTTP 403); thiếu token trả 401.

### Hồ sơ KTPM

- [ ] SRS có Use Case + đặc tả + RTM, khớp chức năng V1 và V2 đang chạy.
- [ ] SDD có kiến trúc, triển khai Docker, ERD 13 bảng, Class, Sequence (đăng nhập, lập hóa đơn, thanh toán), Activity thu phí tháng, bảng API.
- [ ] Test Plan & Report kèm minh chứng 88/88 JUnit PASS và bảng Smoke Test.
- [ ] Kịch bản demo 10 phút đã diễn thử ít nhất một lần (đúng URL và tài khoản trong tài liệu).

### Quy trình & bảo mật

- [ ] File `.env` **không** được commit (đã có trong `.gitignore`); bí mật lấy từ `.env.example`.
- [ ] Các mật khẩu DB / mail / JWT secret từng nằm trong lịch sử Git của nhánh `main` đã được **đổi (xoay vòng)**.
- [ ] Workflow `.github/workflows/ci.yml` đã vào repo; PR vào `main` phải qua cổng `mvn -B test`.
- [ ] Nhánh `main` chỉ nhận thay đổi qua Pull Request đã review.

### Khi demo xong

- [ ] Nếu đã ghi thanh toán thử trên dữ liệu mẫu, ghi rõ hoặc reset: `docker compose down -v && docker compose up -d`.
- [ ] Chuẩn bị phương án dự phòng (screenshot/ghi hình) nếu mạng hoặc Docker Desktop máy bảo vệ trục trặc.

---

*Soạn ngày 30/11/2026 (Asia/Bangkok), đối chiếu mã nguồn và kết quả chạy trên Docker Desktop HH315.*
