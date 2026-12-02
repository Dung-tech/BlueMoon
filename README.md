# 🌙 BlueMoon — Hệ thống quản lý chung cư

Phần mềm quản lý thu phí và cư dân cho **chung cư BlueMoon** (ngã tư Văn Phú, 30 tầng) — bài tập lớn môn **Kỹ thuật phần mềm (IT4082 / IT3180)**.

| Thành phần | Công nghệ |
|---|---|
| Backend | Java 25 LTS · Spring Boot 3.5 · Spring Security + JWT · Spring Data JPA · Flyway · springdoc-openapi · Apache POI |
| Cơ sở dữ liệu | MySQL 8 (utf8mb4, 13 bảng, thời điểm lưu UTC) |
| Frontend | HTML5 · CSS3 · JavaScript ES6 thuần (không React/Node), phục vụ bởi Nginx |
| Triển khai / kiểm thử | Docker Desktop · Docker Compose · JUnit 5 + MockMvc (H2) |

**Hồ sơ môn Kỹ thuật phần mềm (IT4082):** xem [docs/README.md](docs/README.md) (SRS, SDD, Test Plan & Report, quy trình nhóm & demo, GitHub Actions CI).

---

## 1. Kiến trúc

```
Trình duyệt ──► frontend (Nginx :3000) ──/api/*──► backend (Spring Boot :8080) ──JDBC──► mysql (MySQL 8 :3307)
                 HTML/CSS/JS tĩnh                    JWT + RBAC, Flyway, Swagger          volume bluemoon-mysql-data
```

```
BlueMoon/
├── docker-compose.yml        # 3 service: mysql, backend, frontend
├── .env.example              # mẫu biến môi trường (copy thành .env, KHÔNG commit .env)
├── Backend/                  # Spring Boot (Maven)
│   ├── Dockerfile            # multi-stage: Maven build -> Temurin 25 LTS JRE
│   └── src/main/java/com/bluemoon/
│       ├── config/           # SecurityConfig, OpenApiConfig, DataSeeder (dữ liệu mẫu)
│       ├── security/         # JwtService, JwtAuthFilter, AppUser
│       ├── domain/           # 13 entity JPA
│       ├── repository/       # Spring Data JPA
│       ├── service/          # nghiệp vụ: Billing, People, Apartment, Stats, ExcelExport...
│       ├── web/              # REST controller: auth, admin, resident
│       └── dto/ exception/
│   └── src/main/resources/db/migration/           # V1__init (13 bảng) · V2 tài khoản theo căn hộ · V3 nội quy · V4 quỹ tự nguyện · V5 chuyển đi + nhật ký · V6 yêu cầu xe · V7 phản ánh có cấu trúc (Flyway)
└── FrontEnd/                 # HTML/CSS/JS thuần + nginx.conf
    ├── login.html admin.html resident.html index.html
    ├── css/style.css
    └── js/ api.js auth.js ui.js icons.js explorer.js vehicle-requests.js login.js admin.js resident.js
```

### Lược đồ CSDL (19 bảng)

| # | Bảng | Vai trò |
|---|---|---|
| 1 | `can_ho` | Căn hộ — tầng 1 ki-ốt, tầng 2–5 dịch vụ/kỹ thuật, tầng 6–29 căn hộ, tầng 30 penthouse |
| 2 | `cu_dan` | Cư dân (CCCD duy nhất) |
| 3 | `cu_tru` | Hộ / quan hệ với chủ hộ / thường trú – **tạm trú – tạm vắng** (mỗi căn tối đa 1 chủ hộ hiệu lực) |
| 4 | `dang_ky_xe` | Đăng ký xe máy / ô tô (V2, biển số đang hiệu lực là duy nhất) |
| 5 | `tai_khoan` | Tài khoản `ADMIN` / `RESIDENT` (mật khẩu BCrypt); mỗi căn hộ tối đa một tài khoản cư dân (`can_ho_id` duy nhất), tên đăng nhập = số căn, cờ `must_change_password` |
| 6 | `thong_bao` | Thông báo toàn chung cư hoặc theo căn |
| 7 | `phan_anh` | Phản ánh / yêu cầu dịch vụ của cư dân |
| 8 | `dot_thu` | Đợt thu hàng tháng / đợt đóng góp |
| 9 | `khoan_thu` | Danh mục khoản thu (phí dịch vụ, quản lý, gửi xe, điện, nước, internet, đóng góp) |
| 10 | `hoa_don` | Hóa đơn theo căn + đợt (`CHUA_NOP` / `NOP_MOT_PHAN` / `DA_NOP`) |
| 11 | `chi_tiet_hoa_don` | Dòng hóa đơn (đơn giá được copy để hóa đơn cũ không đổi) |
| 12 | `thanh_toan` | Các lần thanh toán (mã giao dịch duy nhất) |
| 13 | `chi_so_tien_ich` | Chỉ số điện / nước / internet theo đợt (V2, căn cứ đối soát) |
| 14 | `noi_quy` | Nội quy tòa nhà do Ban quản trị soạn, cư dân chỉ đọc (migration V3) |
| 15 | `chuyen_di` | Hồ sơ chuyển đi / trả căn: nợ, xác nhận bảo lưu, số cư trú/xe đã kết thúc, hạn lưu trữ chứng từ, trạng thái ẩn danh (V5) |
| 16 | `chuyen_di_cu_dan` | Cư dân thuộc hộ tại thời điểm chuyển đi (để ẩn danh sau này) (V5) |
| 17 | `nhat_ky_kiem_toan` | Nhật ký thao tác nhạy cảm: chuyển đi, ẩn danh, duyệt/từ chối yêu cầu xe (V5) |
| 18 | `yeu_cau_xe` | Yêu cầu đăng ký mới / gia hạn / hủy xe của cư dân, chờ BQL duyệt (V6) |
| 19 | `yeu_cau_xe_tep` | Tệp biểu mẫu đính kèm yêu cầu xe (LONGBLOB, ≤ 2 MB) (V6) |

Hibernate chạy `ddl-auto=validate`: lược đồ chỉ do Flyway tạo. Dữ liệu mẫu do `DataSeeder` nạp khi CSDL trống (mật khẩu băm bằng `PasswordEncoder`).

Biểu phí mẫu theo đề: phí dịch vụ 5.000 đ/m², phí quản lý 7.000 đ/m², **xe máy 70.000 đ/tháng**, **ô tô 1.200.000 đ/tháng**, điện 3.500 đ/kWh, nước 15.000 đ/m³, internet 200.000 đ/tháng, Quỹ vì người nghèo (tự nguyện).

---

## 2. Chạy nhanh bằng Docker Desktop

Yêu cầu: Docker Desktop đang chạy.

```powershell
cd BlueMoon
copy .env.example .env        # rồi sửa mật khẩu & JWT_SECRET trong .env
docker compose up --build -d
docker compose ps             # đợi cả 3 container "healthy"/"running"
```

| Địa chỉ | Mô tả |
|---|---|
| http://localhost:3000 | Giao diện web (đăng nhập) |
| http://localhost:8080/swagger-ui.html | Swagger UI (cũng có qua http://localhost:3000/swagger-ui.html) |
| http://localhost:8080/actuator/health · `/api/health` | Kiểm tra sức khỏe |
| `localhost:3307` | MySQL (user/mật khẩu trong `.env`) |

### Tài khoản demo

| Vai trò | Tên đăng nhập | Mật khẩu | Ghi chú |
|---|---|---|---|
| Ban quản trị | `admin` | `Admin@123` | toàn quyền `/api/admin/**` |
| Cư dân | `1205` | `Cudan@123` | Căn **1205**, chủ hộ Nguyễn Văn An (có hóa đơn, xe, thông báo) |
| Cư dân | `603` | `Cudan@123` | Căn **603**, chủ hộ một căn khác |

> Tài khoản cư dân do Ban quản trị cấp **theo căn hộ** (mỗi căn một tài khoản): tên đăng nhập = số căn, mật khẩu tạm do hệ thống sinh (hiển thị một lần), chủ hộ **bắt buộc đổi mật khẩu** ở lần đăng nhập đầu. Hai tài khoản demo trên đã đổi mật khẩu sẵn để tiện trình diễn.
>
> Số căn: `K01`–`K08` (ki-ốt, tầng 1), `DV201`–`DV503` (dịch vụ/kỹ thuật, tầng 2–5), `601`–`2908` (căn hộ, tầng 6–29, 8 căn/tầng), `PH3001`–`PH3002` (penthouse, tầng 30).

> Hãy đổi mật khẩu demo trước khi dùng thật. Dừng: `docker compose down` · Xóa cả dữ liệu: `docker compose down -v`.

---

## 3. Chức năng

**Ban quản trị (`/api/admin/**`, trang `admin.html`)**
- Tổng quan: số liệu thật (căn hộ, cư dân, tạm trú/tạm vắng, xe, phải thu/đã thu/còn nợ, theo đợt, theo khoản).
- Căn hộ: CRUD, lọc theo tầng/loại/trạng thái, kiểm tra loại căn khớp cấu trúc 30 tầng.
- Cư dân & Cư trú: CRUD cư dân, đăng ký/kết thúc cư trú, tạm trú/tạm vắng, cấp tài khoản cư dân.
- Khoản thu & Đợt thu: CRUD danh mục và đợt thu.
- Hóa đơn & Thanh toán: **lập hóa đơn hàng loạt** theo đợt, xem chi tiết, **ghi nhận thanh toán** (tự cập nhật trạng thái), **xuất Excel .xlsx**.
- Phương tiện & Chỉ số tiện ích: đăng ký/hủy xe trực tiếp, **hàng đợi duyệt yêu cầu xe** của cư dân, nhập chỉ số điện/nước/internet.
- **Chuyển đi / trả căn** (ngăn chi tiết căn hộ): danh sách kiểm tra (công nợ, cư trú, xe, tài khoản) → kết thúc cư trú + xe, xóa tài khoản, căn về “Trống”, giữ hóa đơn theo căn; lịch sử chuyển đi và **ẩn danh dữ liệu cá nhân** (hết hạn lưu trữ 10 năm hoặc yêu cầu theo NĐ 13/2023); nhật ký kiểm toán.
- Thông báo & Phản ánh: gửi thông báo, xử lý phản ánh.

**Cư dân (`/api/resident/**`, trang `resident.html`)**: thông tin căn hộ & nhân khẩu, hóa đơn & lịch sử thanh toán, phương tiện (gửi yêu cầu đăng ký mới / gia hạn kèm biểu mẫu / hủy — **chỉ có hiệu lực sau khi BQL duyệt**), thông báo, gửi/xem phản ánh (biểu mẫu có kiểm tra hợp lệ, báo lỗi theo từng ô, giới hạn tần suất). Mọi tài khoản đều có **đổi mật khẩu**.

API chính: `POST /api/auth/login`, `GET /api/auth/me`, `POST /api/auth/change-password`, `GET /api/admin/stats/overview`, `POST /api/admin/invoices/generate`, `POST /api/admin/payments`, `GET /api/admin/export/invoices`, `GET /api/admin/export/payments`… (xem đầy đủ trên Swagger).

Lỗi trả về JSON thống nhất (`401` chưa đăng nhập, `403` sai quyền, `400` dữ liệu sai, `409` trùng dữ liệu / vi phạm quy trình, `422` biểu mẫu sai kèm `errors[]` theo từng ô, `429` gửi quá nhanh).

---

## 4. Kiểm thử

```powershell
# Có Maven/JDK 25 LTS:
cd Backend
mvn test                      # hoặc .\mvnw.cmd test

# Chỉ cần Docker:
docker run --rm -v "${PWD}\Backend:/app" -w /app maven:3.9-eclipse-temurin-25 mvn -B test
```

92 test JUnit 5 (13 lớp): chuyển đi + ẩn danh, yêu cầu xe (duyệt/từ chối/tệp, thông báo tự động cho cư dân), kiểm tra phản ánh (bảng 24 trường hợp, 422, 429), tài khoản theo căn hộ + đổi mật khẩu lần đầu, quỹ đóng góp tự nguyện, nội quy, trạng thái hóa đơn, quy tắc 30 tầng (bảng quyết định), JWT, phân quyền 401/403, API admin/cư dân, lập hóa đơn, thanh toán một phần/đủ/vượt, mã giao dịch trùng, chỉ số tiện ích, đổi mật khẩu, chủ hộ duy nhất, CCCD trùng, xuất Excel, thông báo lỗi tiếng Việt theo từng trường của API căn hộ. Test dùng H2 (chế độ MySQL), không cần MySQL.

---

## 5. Chạy không dùng Docker (phát triển)

1. Có MySQL 8 tại `localhost:3307` với database `bluemoon_db`.
2. Đặt biến môi trường `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET` rồi `cd Backend && mvn spring-boot:run`.
3. Frontend cần proxy `/api` tới backend (dùng `docker compose up frontend` hoặc Nginx tương đương).

## 6. Bảo mật

- Không commit bí mật: `application.properties` chỉ đọc biến môi trường; `.env` nằm trong `.gitignore`.
- **Các mật khẩu DB / mail / JWT secret từng bị commit ở lịch sử Git cũ cần được đổi (xoay vòng).**
- JWT ký HMAC-SHA (HS256/HS384/HS512 tự chọn theo độ dài secret, tối thiểu 32 byte), BCrypt cho mật khẩu, phân quyền theo URL `/api/admin/**` (ADMIN) và `/api/resident/**` (RESIDENT/ADMIN).


---

## 7. Tài liệu KTPM & CI

Bộ hồ sơ Kỹ thuật phần mềm (IT4082 / IEEE 830, tiếng Việt) và cổng kiểm thử tự động:

| Tài liệu | Mô tả |
|---|---|
| [docs/README.md](docs/README.md) | Mục lục hồ sơ, hướng dẫn xem sơ đồ Mermaid, checklist nộp bài cuối kỳ |
| [docs/01-SRS.md](docs/01-SRS.md) | Đặc tả yêu cầu: phạm vi 30 tầng, tác nhân, biểu phí, chức năng V1+V2, NFR, Use Case, RTM |
| [docs/02-SDD.md](docs/02-SDD.md) | Thiết kế: kiến trúc 3 lớp, triển khai Docker, ERD 13 bảng, Class / Sequence / Activity, REST API, Frontend |
| [docs/03-Test-Plan-and-Report.md](docs/03-Test-Plan-and-Report.md) | Kế hoạch kiểm thử, 92/92 JUnit PASS, Smoke Test Docker Desktop, ma trận phủ yêu cầu |
| [docs/04-Team-Workflow-and-Demo.md](docs/04-Team-Workflow-and-Demo.md) | Quy trình Git/PR/CI, bảo mật `.env`, kịch bản demo 10 phút |
| [.github/workflows/ci.yml](.github/workflows/ci.yml) | GitHub Actions: `mvn -B test` (JDK 25 LTS) và kiểm tra `docker-compose.yml` / Nginx |
