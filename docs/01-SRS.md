# SRS — Đặc tả yêu cầu phần mềm BlueMoon

**Môn học:** IT4082 Kỹ thuật phần mềm (tài liệu làm việc theo bộ IT3180)  
**Đồ án:** Hệ thống quản lý thu phí và cư dân chung cư BlueMoon  
**Phiên bản tài liệu:** 1.0  
**Ngày:** 30/11/2026 (Asia/Bangkok)  
**Phạm vi mã nguồn:** nhánh `feat/rebuild-clean`, lược đồ `Backend/src/main/resources/db/migration/V1__init.sql`  
**Phong cách:** IEEE 830 (rút gọn cho đồ án nhóm nhỏ), tiếng Việt

---

## 1. Giới thiệu

### 1.1 Mục đích

Tài liệu này đặc tả yêu cầu chức năng và phi chức năng của phần mềm **BlueMoon**, dùng làm cơ sở thiết kế, cài đặt, kiểm thử và bảo vệ đồ án. Mọi yêu cầu dưới đây đều đã được hiện thực trong mã nguồn và có thể truy vết sang test (xem ma trận mục 8 và [03-Test-Plan-and-Report.md](03-Test-Plan-and-Report.md)).

### 1.2 Phạm vi sản phẩm

BlueMoon là ứng dụng web giúp **Ban quản trị** thay quy trình thu phí thủ công/Excel bằng hệ thống quản lý tập trung cho chung cư **BlueMoon, ngã tư Văn Phú**:

- Khởi công 2021, hoàn thành 2023 (theo đề bài).
- **30 tầng**, diện tích xây dựng 450 m² (theo đề bài):
  - **Tầng 1:** ki-ốt (`KIOT`)
  - **Tầng 2–5:** dịch vụ / kỹ thuật (`DICH_VU`) — 4 tầng đế
  - **Tầng 6–29:** căn hộ ở (`CAN_HO`) — 24 tầng nhà ở
  - **Tầng 30:** penthouse (`PENTHOUSE`)

Dữ liệu mẫu do `DataSeeder` nạp khi CSDL trống phản ánh đúng cấu trúc này: **8 ki-ốt** (`K01`–`K08`), **12** đơn vị dịch vụ/kỹ thuật (mỗi tầng 2–5 có 3 đơn vị), **192** căn hộ (mỗi tầng 6–29 có 8 căn), **2** penthouse (`PH3001`, `PH3002`) — tổng **214** đơn vị. Quy tắc “loại căn phải khớp tầng” được kiểm tra trong `ApartmentService.expectedType` và test bảng quyết định `ApartmentRulesTest`.

Sản phẩm gồm hai cổng:

- Cổng **Ban quản trị** (`admin.html`, API `/api/admin/**`) — quản lý căn hộ, cư dân/cư trú, khoản thu, đợt thu, lập hóa đơn, ghi nhận thanh toán, xe, chỉ số tiện ích, thống kê, xuất Excel, thông báo và phản ánh.
- Cổng **Cư dân** (`resident.html`, API `/api/resident/**`) — xem thông tin căn hộ & nhân khẩu, hóa đơn và lịch sử thanh toán của đúng căn mình, phương tiện, thông báo, gửi/xem phản ánh; mọi tài khoản đều đổi được mật khẩu.

**Ngoài phạm vi (không triển khai trong bản này):** thanh toán tự động qua cổng trung gian (SePay/VNPay), ứng dụng di động native, cổng dành cho cơ quan chức năng, và frontend React (nhóm dùng HTML/CSS/JS thuần + Nginx).

### 1.3 Định nghĩa và từ viết tắt

| Thuật ngữ | Nghĩa trong hệ thống |
|---|---|
| BQT / `ADMIN` | Vai trò Ban quản trị; được phép gọi `/api/admin/**` |
| Cư dân / `RESIDENT` | Vai trò cư dân; chỉ được gọi `/api/resident/**` (và API xác thực dùng chung) |
| Đợt thu (`dot_thu`) | Kỳ thu phí: `HANG_THANG` hoặc `DONG_GOP`; trạng thái `MO` / `DONG` |
| Khoản thu (`khoan_thu`) | Danh mục phí: loại, cách tính, đơn giá, bắt buộc/tự nguyện |
| Hóa đơn (`hoa_don`) | Một hóa đơn / một căn / một đợt; trạng thái `CHUA_NOP`, `NOP_MOT_PHAN`, `DA_NOP` |
| Cư trú (`cu_tru`) | Gắn cư dân với căn trong một khoảng thời gian; có quan hệ với chủ hộ; loại `THUONG_TRU`, `TAM_TRU`, `TAM_VANG` |
| JWT | JSON Web Token, ký HMAC-SHA, gửi qua header `Authorization: Bearer …` |
| Flyway | Công cụ dịch chuyển lược đồ; `V1__init.sql` tạo 13 bảng, `V2`–`V7` chỉ thêm (tài khoản theo căn hộ, nội quy, quỹ tự nguyện, chuyển đi + nhật ký, yêu cầu xe, phản ánh có cấu trúc) |
| V1 / V2 | V1: nghiệp vụ cốt lõi theo đề; V2: phí gửi xe và thu hộ điện/nước/internet |

### 1.4 Tài liệu tham chiếu

- Đề bài đồ án BlueMoon (*De tai bai tap lon.pdf* / Bộ bài tập IT3180).
- Lược đồ và mã nguồn: `V1__init.sql`, các lớp `com.bluemoon.*`, `FrontEnd/`, `docker-compose.yml`.
- [02-SDD.md](02-SDD.md), [03-Test-Plan-and-Report.md](03-Test-Plan-and-Report.md), [README.md](../README.md).

---

## 2. Mô tả tổng quan

### 2.1 Góc nhìn sản phẩm

Hệ thống là kiến trúc 3 lớp, đóng gói bằng Docker Compose:

```mermaid
flowchart LR
  U[Trình duyệt] --> FE[frontend Nginx :3000]
  FE -->|/api /swagger-ui /actuator/health| BE[backend Spring Boot :8080]
  BE -->|JDBC utf8mb4 UTC| DB[mysql MySQL 8 :3307]
```

Chi tiết triển khai xem SDD mục 2.

### 2.2 Tác nhân

| Tác nhân | Vai trò CSDL (`tai_khoan.vai_tro`) | Mô tả |
|---|---|---|
| **Ban quản trị** | `ADMIN` | Đăng nhập, quản lý toàn bộ nghiệp vụ tòa nhà, ghi nhận thanh toán, xem thống kê, xuất Excel, gửi thông báo, xử lý phản ánh. Tài khoản mẫu: `admin` / `Admin@123`. |
| **Cư dân** | `RESIDENT` | Đăng nhập, xem dữ liệu đúng căn hộ gắn với tài khoản, gửi phản ánh, đổi mật khẩu. Tài khoản mẫu: `1205` / `Cudan@123` (Nguyễn Văn An, chủ hộ căn **1205**); `603` / `Cudan@123`. Tên đăng nhập của cư dân là số căn hộ. |

Mỗi căn hộ có tối đa một tài khoản (`uk_tai_khoan_can_ho`, V2) và một tài khoản gắn tối đa một `cu_dan` (`uk_tai_khoan_cu_dan`). Cư dân không được gọi API quản trị (HTTP 403). Người chưa đăng nhập hoặc token không hợp lệ nhận HTTP 401.

### 2.3 Biểu phí đã cài đặt

Đơn giá dưới đây là giá danh mục do `DataSeeder` nạp (và kiểm thử trong `BillingServiceTest` / `SecurityApiTest`). Ban quản trị có thể sửa danh mục qua API, nhưng **hóa đơn đã lập giữ nguyên đơn giá đã copy** vào `chi_tiet_hoa_don`.

| Mã (`khoan_thu.ma`) | Tên | Loại | Cách tính | Đơn giá | Đơn vị | Bắt buộc |
|---|---|---|---|---:|---|---|
| `PHI_DICH_VU` | Phí dịch vụ chung cư | `DICH_VU` | `THEO_M2` | 5.000 | đ/m²/tháng | Có |
| `PHI_QUAN_LY` | Phí quản lý chung cư | `QUAN_LY` | `THEO_M2` | 7.000 | đ/m²/tháng | Có |
| `GUI_XE_MAY` | Phí gửi xe máy | `GUI_XE` | `THEO_XE` | 70.000 | đ/xe/tháng | Có (V2, nếu căn có xe máy hiệu lực) |
| `GUI_O_TO` | Phí gửi ô tô | `GUI_XE` | `THEO_XE` | 1.200.000 | đ/xe/tháng | Có (V2, nếu căn có ô tô hiệu lực) |
| `TIEN_DIEN` | Tiền điện (thu hộ) | `DIEN` | `THEO_CHI_SO` | 3.500 | đ/kWh | Có (V2, khi đã nhập chỉ số) |
| `TIEN_NUOC` | Tiền nước (thu hộ) | `NUOC` | `THEO_CHI_SO` | 15.000 | đ/m³ | Có (V2, khi đã nhập chỉ số) |
| `INTERNET` | Internet (thu hộ) | `INTERNET` | `THEO_CHI_SO` | 200.000 | đ/tháng | Có (V2, khi đã nhập chỉ số) |
| `QUY_VI_NGUOI_NGHEO` | Quỹ vì người nghèo | `DONG_GOP` | `TU_NGUYEN` | 100.000 | đ/hộ | Không — chỉ đưa vào hóa đơn đợt `DONG_GOP` với mức gợi ý |

Ràng buộc nghiệp vụ đã cài: khoản loại `DONG_GOP` **không được** đánh dấu bắt buộc (`BillingService.createFee` / `updateFee`).

Ví dụ tính phí tháng (không kể tiện ích) cho căn **1205** (62 m², 2 xe máy, 1 ô tô), đúng công thức test `generateInvoicesForNewPeriodIsIdempotentAndUsesBriefPrices`:

`62 × 5.000 + 62 × 7.000 + 2 × 70.000 + 1.200.000 = 2.084.000 đ`.

### 2.4 Giả định và phụ thuộc

- Docker Desktop (hoặc Docker Engine + Compose) có sẵn trên máy chạy.
- Bí mật (`MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `JWT_SECRET` ≥ 32 byte) nằm trong file `.env` (không commit).
- Đồng hồ thời điểm thanh toán và `created_at` / `updated_at` lưu **UTC**.
- Dữ liệu mẫu chỉ nạp khi bảng `tai_khoan` còn trống (`SEED_ENABLED=true`).

---

## 3. Yêu cầu chức năng

Mã yêu cầu dùng trong ma trận truy vết. “Đã cài” nghĩa là có API + giao diện hoặc logic tương ứng trong mã nguồn hiện tại.

### 3.1 V1 — Nghiệp vụ cốt lõi

| ID | Yêu cầu | Tác nhân | Hiện thực chính |
|---|---|---|---|
| **FR-V1-01** | Đăng nhập bằng tên và mật khẩu, nhận JWT; sai mật khẩu trả 401; thiếu trường trả 400 | Cả hai | `POST /api/auth/login`, `AuthService`, `SecurityConfig` |
| **FR-V1-02** | Xem thông tin tài khoản hiện tại (`GET /api/auth/me`) và **đổi mật khẩu** (phải đúng mật khẩu hiện tại, mật khẩu mới phải khác mật khẩu cũ) | Cả hai | `POST /api/auth/change-password` |
| **FR-V1-03** | CRUD căn hộ; lọc theo tầng / loại / trạng thái / từ khóa; số căn là duy nhất; loại căn phải khớp quy tắc 30 tầng; không xóa căn đang có cư dân hiệu lực | ADMIN | `/api/admin/apartments`, `ApartmentService` |
| **FR-V1-04** | CRUD cư dân; CCCD là duy nhất (khi có giá trị) | ADMIN | `/api/admin/residents`, `PeopleService` |
| **FR-V1-05** | Quản lý cư trú: thêm/sửa, kết thúc cư trú, thường trú / tạm trú / tạm vắng, quan hệ với chủ hộ; **mỗi căn tối đa 1 chủ hộ đang hiệu lực** (`la_chu_ho = 1` và `den_ngay IS NULL`) | ADMIN | `/api/admin/residencies`, ràng buộc `uk_cu_tru_chu_ho_hieu_luc` |
| **FR-V1-06** | Cấp tài khoản vai trò `RESIDENT` gắn với một cư dân | ADMIN | `POST /api/admin/accounts` |
| **FR-V1-07** | CRUD danh mục khoản thu (mã duy nhất, loại, cách tính, đơn giá, bắt buộc, kích hoạt) | ADMIN | `/api/admin/fees` |
| **FR-V1-08** | CRUD đợt thu (`HANG_THANG` / `DONG_GOP`, `MO` / `DONG`, mã đợt duy nhất) | ADMIN | `/api/admin/periods` |
| **FR-V1-09** | Lập hóa đơn hàng loạt cho mọi căn **không trống** trong một đợt đang `MO`; bỏ qua căn đã có hóa đơn (idempotent); không lập thêm khi đợt đã `DONG`; copy đơn giá vào dòng hóa đơn; một căn một hóa đơn mỗi đợt | ADMIN | `POST /api/admin/invoices/generate`, `BillingService.generateInvoices` |
| **FR-V1-10** | Tra cứu hóa đơn theo đợt / trạng thái / căn; xem chi tiết dòng; không xóa hóa đơn đã có thanh toán | ADMIN | `/api/admin/invoices` |
| **FR-V1-11** | Ghi nhận thanh toán (`TIEN_MAT` / `CHUYEN_KHOAN` / `QR`); mã giao dịch (nếu có) là duy nhất; không cho nộp vượt số còn nợ; không nộp thêm khi đã `DA_NOP`; cập nhật nguyên tử `CHUA_NOP` → `NOP_MOT_PHAN` → `DA_NOP` | ADMIN | `POST /api/admin/payments`, `HoaDon.capNhatTrangThai` |
| **FR-V1-12** | Thống kê tổng quan từ dữ liệu thật: căn hộ (tổng / đang ở / cho thuê / trống), cư dân hiệu lực, tạm trú, tạm vắng, xe, hóa đơn theo trạng thái, phải thu / đã thu / còn nợ / tỷ lệ thu, phản ánh mới và đang xử lý, thống kê theo đợt và theo khoản | ADMIN | `GET /api/admin/stats/overview`, `StatsService` |
| **FR-V1-13** | Xuất Excel `.xlsx` danh sách hóa đơn (lọc theo đợt tùy chọn) và lịch sử thanh toán | ADMIN | `GET /api/admin/export/invoices`, `GET /api/admin/export/payments` |
| **FR-V1-14** | Gửi / xóa thông báo (toàn tòa khi `can_ho_id` rỗng, hoặc theo căn); loại `CHUNG`, `THU_PHI`, `KHAN_CAP`, `SU_KIEN` | ADMIN | `/api/admin/notifications` |
| **FR-V1-15** | Xem và cập nhật phản ánh (trạng thái `MOI` / `DANG_XU_LY` / `DA_XU_LY` / `TU_CHOI`, có phản hồi) | ADMIN | `/api/admin/feedback` |
| **FR-V1-16** | Cư dân xem thông tin căn hộ, nhân khẩu và phương tiện của căn mình | RESIDENT | `GET /api/resident/apartment` |
| **FR-V1-17** | Cư dân xem hóa đơn (kèm dòng) và lịch sử thanh toán **chỉ của căn mình**; không xem hóa đơn căn khác (403) | RESIDENT | `/api/resident/invoices`, `/api/resident/payments` |
| **FR-V1-18** | Cư dân xem thông báo (toàn tòa + đúng căn) và gửi / xem phản ánh của mình | RESIDENT | `/api/resident/notifications`, `/api/resident/feedback` |

### 3.2 V2 — Phương tiện, chỉ số tiện ích và tích hợp vào hóa đơn

| ID | Yêu cầu | Tác nhân | Hiện thực chính |
|---|---|---|---|
| **FR-V2-01** | Đăng ký / sửa / kết thúc đăng ký xe máy hoặc ô tô theo căn (và tùy chọn theo cư dân); **biển số đang hiệu lực là duy nhất** (`bien_so_hieu_luc`) | ADMIN (cư dân chỉ xem) | `/api/admin/vehicles`, `GET /api/resident/vehicles` |
| **FR-V2-02** | Nhập / sửa / xóa chỉ số điện, nước, internet theo cặp (căn, đợt); chỉ số mới ≥ chỉ số cũ; một loại chỉ số không trùng trong cùng căn+đợt; nếu không nhập sẵn số tiền thì tính = tiêu thụ × đơn giá (internet tính 1 tháng × đơn giá) | ADMIN | `/api/admin/utility-readings`, `BillingService.tinhTienTienIch` |
| **FR-V2-03** | Khi lập hóa đơn đợt `HANG_THANG`, cộng phí xe theo số xe **đang hiệu lực** (`den_ngay IS NULL`) và cộng dòng tiện ích từ chỉ số đã nhập của đúng đợt | ADMIN | `BillingService.buildInvoice` |
| **FR-V2-04** | Thống kê số xe máy / ô tô đang hiệu lực trên trang tổng quan | ADMIN | trường `xeMay`, `oTo` trong `Overview` |

### 3.3 Yêu cầu hỗ trợ vận hành

| ID | Yêu cầu | Hiện thực |
|---|---|---|
| **FR-OPS-01** | Kiểm tra sống không cần đăng nhập | `GET /api/health` (JSON `status=UP`, `service=bluemoon-backend`) và `GET /actuator/health` |
| **FR-OPS-02** | Tài liệu API công khai (Swagger / OpenAPI) | `GET /swagger-ui.html`, `/v3/api-docs` (permitAll) |

---

## 4. Yêu cầu phi chức năng

| ID | Nhóm | Yêu cầu | Hiện thực đã kiểm chứng |
|---|---|---|---|
| **NFR-01** | Bảo mật — xác thực | API nghiệp vụ yêu cầu JWT; login, health, actuator health/info, Swagger được phép ẩn danh. Token ký HMAC-SHA (HS256/HS384/HS512 theo độ dài secret, **tối thiểu 32 byte**). Thời hạn mặc định `JWT_EXPIRATION_MS=86400000` (24 giờ). | `SecurityConfig`, `JwtService`, `JwtServiceTest` |
| **NFR-02** | Bảo mật — phân quyền (RBAC) | `/api/admin/**` chỉ `ADMIN`; `/api/resident/**` cho `RESIDENT` hoặc `ADMIN`. Sai quyền → 403 JSON; chưa đăng nhập / token giả → 401 JSON. | `SecurityConfig`, `SecurityApiTest`, Smoke Test HH315 |
| **NFR-03** | Bảo mật — dữ liệu nhạy cảm | Mật khẩu chỉ lưu BCrypt. Bí mật đọc từ biến môi trường / `.env`; `.env` nằm trong `.gitignore`. **Các mật khẩu DB, mail và JWT secret từng bị commit trên lịch sử nhánh `main` phải được đổi.** | `application.properties`, `.gitignore`, README mục 6 |
| **NFR-04** | Toàn vẹn lược đồ | Lược đồ chỉ do Flyway tạo (`V1__init.sql` + các bản thêm `V2`–`V7`, không bao giờ sửa file đã áp). Runtime dùng `spring.jpa.hibernate.ddl-auto=validate` (không để Hibernate tự sửa bảng). | `application.properties`, `docker-compose.yml` |
| **NFR-05** | Triển khai | Ba service Docker Compose: `mysql` (`bluemoon-mysql`, cổng host 3307), `backend` (`bluemoon-backend`, 8080), `frontend` (`bluemoon-frontend`, 3000). Health check từng service; backend chờ MySQL `healthy`; frontend chờ backend `healthy`. `restart: unless-stopped`. | `docker-compose.yml`, Dockerfiles, Smoke Test |
| **NFR-06** | Sao lưu và phục hồi (vận hành) | Dữ liệu MySQL nằm trên volume Docker `bluemoon-mysql-data`. `docker compose down` **giữ** volume; `docker compose down -v` **xóa** toàn bộ dữ liệu. Sao lưu do nhóm vận hành thực hiện bằng `mysqldump` / backup volume (ứng dụng **không** có màn hình sao lưu riêng). | `docker-compose.yml`, README |
| **NFR-07** | Hiệu năng và sẵn sàng | Chỉ mục đã tạo trên tầng, tên cư dân, cư trú hiệu lực, xe theo căn, trạng thái hóa đơn/phản ánh, thời điểm thanh toán, thông báo. Nginx gzip cho CSS/JS/JSON. JVM `-XX:MaxRAMPercentage=75`. Thời điểm xử lý UTC. Hệ thống hướng tới phục vụ liên tục (container tự khởi động lại). Không cam kết SLA số mili giây vì chưa đo tải chính thức. | `V1__init.sql`, Dockerfiles, `nginx.conf` |
| **NFR-08** | Giao diện lỗi thống nhất | Lỗi trả JSON (`status`, `error`, `message`, `path`, …). Mã thường gặp: 400 dữ liệu sai, 401 chưa đăng nhập/sai mật khẩu, 403 sai quyền, 404 không tìm thấy, 409 trùng hoặc xung đột. | `GlobalExceptionHandler`, `ApiException` |
| **NFR-09** | Kiểm thử tự động và CI | 92 test JUnit 5 chạy trên H2 (chế độ MySQL) không cần MySQL thật. CI chạy `mvn -B test` khi push `main`/`feat/**` và khi mở PR vào `main`. | xem [03-Test-Plan-and-Report.md](03-Test-Plan-and-Report.md), `.github/workflows/ci.yml` |
| **NFR-10** | CORS và proxy | Backend cho phép origin `http://localhost:3000`, `http://127.0.0.1:3000`. Trình duyệt gọi API cùng origin qua Nginx (`/api/` → `backend:8080`). | `SecurityConfig`, `FrontEnd/nginx.conf` |

---

## 5. Sơ đồ Use Case

```mermaid
flowchart TB
  subgraph TacNhan["Tác nhân"]
    Admin((Ban quản trị<br/>ADMIN))
    Resident((Cư dân<br/>RESIDENT))
  end

  subgraph Auth["Xác thực"]
    UC01[UC01 Đăng nhập nhận JWT]
    UC02[UC02 Đổi mật khẩu / xem hồ sơ]
  end

  subgraph QuanLy["Quản lý tòa nhà — ADMIN"]
    UC03[UC03 Quản lý căn hộ]
    UC04[UC04 Quản lý cư dân]
    UC05[UC05 Quản lý cư trú - tạm trú/tạm vắng]
    UC06[UC06 Cấp tài khoản cư dân]
    UC12[UC12 Đăng ký / hủy phương tiện]
    UC13[UC13 Nhập chỉ số tiện ích]
    UC16[UC16 Gửi thông báo]
    UC17[UC17 Xử lý phản ánh]
  end

  subgraph ThuPhi["Thu phí — ADMIN"]
    UC07[UC07 Quản lý khoản thu]
    UC08[UC08 Quản lý đợt thu]
    UC09[UC09 Lập hóa đơn hàng loạt]
    UC10[UC10 Ghi nhận thanh toán]
    UC11[UC11 Tra cứu hóa đơn]
    UC14[UC14 Xem thống kê tổng quan]
    UC15[UC15 Xuất Excel hóa đơn / thanh toán]
  end

  subgraph CongDan["Cổng cư dân — RESIDENT"]
    UC18[UC18 Xem căn hộ và nhân khẩu]
    UC19[UC19 Xem hóa đơn và thanh toán của căn]
    UC20[UC20 Xem phương tiện của căn]
    UC21[UC21 Xem thông báo]
    UC22[UC22 Gửi / xem phản ánh]
  end

  Admin --> UC01
  Admin --> UC02
  Admin --> UC03
  Admin --> UC04
  Admin --> UC05
  Admin --> UC06
  Admin --> UC07
  Admin --> UC08
  Admin --> UC09
  Admin --> UC10
  Admin --> UC11
  Admin --> UC12
  Admin --> UC13
  Admin --> UC14
  Admin --> UC15
  Admin --> UC16
  Admin --> UC17

  Resident --> UC01
  Resident --> UC02
  Resident --> UC18
  Resident --> UC19
  Resident --> UC20
  Resident --> UC21
  Resident --> UC22

  UC09 -.-> UC12
  UC09 -.-> UC13
```

---

## 6. Đặc tả các Use Case chính

### UC01 — Đăng nhập, nhận JWT

| Mục | Nội dung |
|---|---|
| Tác nhân | ADMIN, RESIDENT |
| Mục tiêu | Xác thực và nhận token để gọi các API được bảo vệ |
| Tiền điều kiện | Tài khoản tồn tại, `kich_hoat = 1`, biết đúng mật khẩu |
| Luồng chính | 1. Người dùng nhập tên và mật khẩu trên `login.html` hoặc gọi `POST /api/auth/login` với JSON `{ "username", "password" }`. 2. `AuthService` xác thực qua `AuthenticationManager`. 3. Hệ thống cấp JWT (claim `uid`, `role`, `sub`), kiểu `Bearer`, thời hạn theo `JWT_EXPIRATION_MS`, kèm `UserInfo`. 4. Cập nhật `lan_dang_nhap_cuoi` (UTC). 5. Frontend lưu token vào `localStorage` (`bm_token`, `bm_user`) và chuyển tới `admin.html` hoặc `resident.html` tùy vai trò. |
| Ngoại lệ | Sai tên/mật khẩu → 401 `"Sai tên đăng nhập hoặc mật khẩu"`. Thiếu trường → 400. Tài khoản vô hiệu không đăng nhập được. |
| Hậu điều kiện | Token hợp lệ được dùng trong header `Authorization: Bearer …`. |

### UC09 — Lập hóa đơn hàng loạt

| Mục | Nội dung |
|---|---|
| Tác nhân | ADMIN |
| Mục tiêu | Sinh hóa đơn cho mọi căn đang sử dụng trong một đợt thu |
| Tiền điều kiện | Đã đăng nhập ADMIN. Đợt thu tồn tại và `trang_thai = MO`. Danh mục khoản thu đã kích hoạt. |
| Luồng chính | 1. ADMIN gọi `POST /api/admin/invoices/generate` với `{ "dotThuId" }`. 2. Với mỗi căn `trang_thai ≠ TRONG`: nếu đã có hóa đơn của đợt thì bỏ qua. 3. Đợt `HANG_THANG`: cộng dòng phí bắt buộc `THEO_M2` (diện tích × đơn giá), `THEO_XE` (số xe hiệu lực đúng loại), `CO_DINH`; sau đó cộng dòng từ `chi_so_tien_ich` của đúng căn+đợt. 4. Đợt `DONG_GOP`: chỉ thêm khoản loại `DONG_GOP` (mức gợi ý tự nguyện). 5. Mã hóa đơn = `HD-{maDot}-{soCan}`; `han_nop` lấy từ đợt; `tong_tien` = tổng `thanh_tien`; trạng thái ban đầu `CHUA_NOP` nếu chưa thu. 6. Trả `GenerateResult` (`soHoaDonTao`, `soBoQua`, tổng tiền). |
| Ngoại lệ | Đợt `DONG` → 400 `"Đợt thu đã đóng, không thể lập thêm hóa đơn"`. Gọi lần hai trên cùng đợt: `soHoaDonTao = 0`, `soBoQua` = số căn đã có hóa đơn (idempotent). |
| Hậu điều kiện | Ràng buộc `uk_hoa_don_can_dot` bảo đảm tối đa một hóa đơn / căn / đợt. |

### UC10 — Ghi nhận thanh toán và chuyển trạng thái

| Mục | Nội dung |
|---|---|
| Tác nhân | ADMIN |
| Mục tiêu | Ghi một lần nộp và cập nhật trạng thái hóa đơn trong cùng giao dịch |
| Tiền điều kiện | Hóa đơn tồn tại, chưa `DA_NOP`. Số tiền > 0 và ≤ số còn nợ. |
| Luồng chính | 1. ADMIN gọi `POST /api/admin/payments` với `hoaDonId`, `soTien`, `phuongThuc` (`TIEN_MAT` / `CHUYEN_KHOAN` / `QR`), tùy chọn `maGiaoDich`, `nguoiNop`, `ghiChu`. 2. Hệ thống cộng `da_thanh_toan`, gọi `HoaDon.capNhatTrangThai()`: còn 0 đồng đã nộp → `CHUA_NOP`; 0 < đã nộp < tổng → `NOP_MOT_PHAN`; đã nộp ≥ tổng → `DA_NOP`. 3. Lưu `thoi_diem` UTC và `nguoi_ghi_nhan_id` là tài khoản đang đăng nhập. |
| Ngoại lệ | Đã `DA_NOP` → 409. Nộp vượt còn nợ → 400. Trùng `maGiaoDich` → 409 `"Mã giao dịch đã tồn tại"`. |
| Hậu điều kiện | `con_no = max(tong_tien - da_thanh_toan, 0)`. Có thể nộp nhiều lần cho đến khi đủ. |

Minh chứng thật (Smoke Test HH315, 30/11/2026 19:09 Asia/Bangkok): hóa đơn `HD-DG-NGHEO-2026-1007` (căn 1007, Quỹ vì người nghèo, 100.000 đ) được nộp 50.000 đ tiền mặt rồi 50.000 đ chuyển khoản (`SMOKE-76`), kết thúc ở `DA_NOP`, còn nợ 0.

### UC05 — Quản lý cư trú (chủ hộ, tạm trú, tạm vắng)

| Mục | Nội dung |
|---|---|
| Tác nhân | ADMIN |
| Mục tiêu | Ghi nhận nhân khẩu trong hộ, quan hệ với chủ hộ và biến động cư trú |
| Tiền điều kiện | Cư dân và căn hộ đã tồn tại |
| Luồng chính | 1. Thêm cư trú với `laChuHo`, `quanHeChuHo` (`CHU_HO` / `VO_CHONG` / `CON` / `BO_ME` / `ANH_CHI_EM` / `NGUOI_THUE` / `KHAC`), `loaiCuTru`, `tuNgay`, `denNgay` tùy chọn. 2. `laChuHo` phải khớp `quanHeChuHo = CHU_HO`. 3. Kết thúc cư trú bằng `POST /api/admin/residencies/{id}/end`. |
| Ngoại lệ | Thêm chủ hộ hiệu lực khi căn đã có chủ hộ hiệu lực → 409 `"đã có chủ hộ đang hiệu lực"` (cả lớp service và ràng buộc `UNIQUE chu_ho_hieu_luc`). |
| Hậu điều kiện | Lịch sử cư trú được giữ (`den_ngay` khác NULL = hết hiệu lực). |

### UC14 — Xem thống kê tổng quan

| Mục | Nội dung |
|---|---|
| Tác nhân | ADMIN |
| Mục tiêu | Nắm hiện trạng thu phí và cư dân bằng số liệu tính từ CSDL, không dùng số cứng trên giao diện |
| Luồng chính | `GET /api/admin/stats/overview` trả `Overview`: `tongCanHo`, `canHoDangO`, `canHoChoThue`, `canHoTrong`, `tongCuDan`, `tamTru`, `tamVang`, `xeMay`, `oTo`, `tongHoaDon`, `hoaDonChuaNop`, `hoaDonNopMotPhan`, `hoaDonDaNop`, `tongPhaiThu`, `tongDaThu`, `tongConNo`, `tyLeThu`, `phanAnhMoi`, `phanAnhDangXuLy`, `theoDotThu`, `theoKhoanThu`. Trang `#overview` của `admin.js` hiển thị đúng các trường này. |

Số liệu đo được trên Docker Desktop HH315 lúc 19:31 (Asia/Bangkok) ngày 30/11/2026 — xem bảng Smoke Test trong tài liệu kiểm thử.

### Các Use Case còn lại (tóm tắt)

| UC | Tóm tắt luồng | API chính |
|---|---|---|
| UC02 | Đổi mật khẩu sau khi kiểm tra mật khẩu hiện tại | `POST /api/auth/change-password`, `GET /api/auth/me` |
| UC03 | Thêm/sửa/xóa/lọc căn hộ; từ chối loại sai tầng hoặc trùng số căn | `/api/admin/apartments` |
| UC04 | CRUD cư dân; từ chối CCCD trùng | `/api/admin/residents` |
| UC06 | Tạo tài khoản `RESIDENT` gắn `cu_dan_id` | `POST /api/admin/accounts` |
| UC07–UC08 | CRUD khoản thu và đợt thu | `/api/admin/fees`, `/api/admin/periods` |
| UC11 | Lọc và xem chi tiết hóa đơn | `GET /api/admin/invoices`, `GET /api/admin/invoices/{id}` |
| UC12 | Đăng ký/sửa/kết thúc xe; biển số hiệu lực duy nhất | `/api/admin/vehicles` |
| UC13 | Nhập chỉ số; từ chối chỉ số mới < chỉ số cũ | `/api/admin/utility-readings` |
| UC15 | Tải `hoa-don.xlsx` / `thanh-toan.xlsx` (Content-Type OOXML, chữ ký file `PK`) | `/api/admin/export/invoices`, `/api/admin/export/payments` |
| UC16–UC17 | Thông báo và xử lý phản ánh | `/api/admin/notifications`, `/api/admin/feedback` |
| UC18–UC22 | Cổng cư dân chỉ đọc dữ liệu đúng căn (trừ việc gửi phản ánh) | `/api/resident/**` |

---

## 7. Yêu cầu giao diện

- **Web Ban quản trị** — 7 màn hình trong `FrontEnd/js/admin.js`: Tổng quan, Căn hộ, Cư dân & Cư trú, Khoản thu & Đợt thu, Hóa đơn & Thanh toán, Phương tiện & Tiện ích, Thông báo & Phản ánh.
- **Web Cư dân** — 4 màn hình trong `FrontEnd/js/resident.js`: Thông tin căn hộ, Hóa đơn & Thanh toán, Phương tiện, Thông báo & Phản ánh.
- **Đăng nhập** — `login.html`, có nút điền sẵn tài khoản demo.
- **API docs** — Swagger UI tại `http://localhost:8080/swagger-ui.html` (cũng proxy qua cổng 3000).

---

## 8. Ma trận truy vết yêu cầu (RTM)

| Yêu cầu | Use Case | Thiết kế (SDD) | Kiểm thử |
|---|---|---|---|
| FR-V1-01 | UC01 | Sequence 1 — Đăng nhập JWT & RBAC | `SecurityApiTest.loginWithWrongPasswordReturns401`, `loginWithBlankFieldsReturns400`; `JwtServiceTest` |
| FR-V1-02 | UC02 | AuthService / AuthController | `AuthAndPeopleServiceTest.changePasswordRequiresCurrentPassword` |
| FR-V1-03 | UC03 | ApartmentService, quy tắc 30 tầng | `ApartmentRulesTest` (7 case), `apartmentTypeMustMatchFloor`, `duplicateApartmentNumberIsRejected`; `adminCanReadSeededData` (214 căn, tầng 30 = `PENTHOUSE`) |
| FR-V1-04 | UC04 | PeopleService | `duplicateCccdIsRejected` |
| FR-V1-05 | UC05 | PeopleService + `uk_cu_tru_chu_ho_hieu_luc` | `onlyOneActiveHeadPerApartmentAndTamTruWorks` |
| FR-V1-06 / FR-V3-02 | UC06 | `POST /api/admin/accounts` | `AccountFundRulesApiTest` (cấp tài khoản theo căn hộ, một căn một tài khoản, chủ hộ bắt buộc) và đăng nhập cư dân `1205` / `603` |
| FR-V1-07 | UC07 | BillingService fees | `voluntaryFeeCannotBeMandatory`; `adminCanReadSeededData` (đơn giá `GUI_XE_MAY` = 70.000, `GUI_O_TO` = 1.200.000) |
| FR-V1-08 | UC08 | BillingService periods | `closedPeriodCannotGenerate` |
| FR-V1-09 | UC09 | Sequence 2 — Sinh hóa đơn đợt thu | `generateInvoicesForNewPeriodIsIdempotentAndUsesBriefPrices`, `closedPeriodCannotGenerate` |
| FR-V1-10 | UC11 | BillingAdminController invoices | `SecurityApiTest`, Smoke Test danh sách hóa đơn |
| FR-V1-11 | UC10 | Sequence 3 — Thanh toán & trạng thái | `HoaDonStatusTest` (3), `partialThenFullPaymentUpdatesStatus`, `overpaymentIsRejected`, `duplicateTransactionCodeIsRejected`; Smoke Test 2 đợt nộp |
| FR-V1-12 | UC14 | StatsService | `adminCanReadSeededData` (`tongCanHo=214`, `theoDotThu` không rỗng); Smoke Test overview |
| FR-V1-13 | UC15 | ExcelExportService | `excelExportReturnsXlsx`; Smoke Test `.xlsx` chữ ký `PK` |
| FR-V1-14, FR-V1-15, FR-V1-18 | UC16, UC17, UC21, UC22 | CommunicationService | `residentCanSubmitFeedback`; `residentIsForbiddenFromAdminButSeesOwnData` (notifications) |
| FR-V1-16, FR-V1-17 | UC18, UC19 | ResidentController (chặn hóa đơn căn khác) | `residentIsForbiddenFromAdminButSeesOwnData`, `residentCannotReadOtherApartmentInvoice` |
| FR-V2-01, FR-V2-04 | UC12, UC20 | VehicleService | Cư dân căn 1205 thấy 3 xe (`hasSize(3)`); Smoke Test `xeMay+oTo = 47` |
| FR-V2-02, FR-V2-03 | UC13, UC09 | BillingService readings + buildInvoice | `utilityReadingAmountIsComputedFromUnitPrice` (200 kWh × 3.500); generate invoice gồm phí xe |
| FR-OPS-01, FR-OPS-02 | — | HealthController, OpenApiConfig | `healthIsPublic`, `swaggerDocsArePublic`; Smoke Test health 200 UP |
| NFR-01, NFR-02 | UC01 | Sequence 1, SecurityConfig | `adminEndpointWithoutTokenReturns401Json`, `invalidTokenReturns401`, `residentIsForbiddenFromAdminButSeesOwnData`; `JwtServiceTest` (4) |
| NFR-04, NFR-05 | — | SDD triển khai Docker | Job CI `docker-validate`; Smoke Test 3 container `healthy` |
| NFR-09 | — | CI `backend-test` | 92/92 PASS (Surefire) |

---

## Bổ sung phiên bản 2026-12-02 (bản sửa đổi P1–P3)

### Quy ước số căn hộ (`can_ho.so_can`)
Số căn là mã duy nhất, lấy từ tầng và số thứ tự trên tầng (khớp `ApartmentService.expectedType` và `DataSeeder`):

| Loại | Tầng | Mẫu mã | Ví dụ | Số lượng |
|---|---|---|---|---:|
| Ki-ốt `KIOT` | 1 | `K` + số thứ tự 2 chữ số (01–08) | `K01`, `K08` | 8 |
| Dịch vụ / kỹ thuật `DICH_VU` | 2–5 | `DV` + tầng + `0` + thứ tự (1–3) | `DV201`, `DV503` | 12 |
| Căn hộ `CAN_HO` | 6–29 | tầng + số thứ tự 2 chữ số (01–08) | `601`, `1205`, `2908` | 192 |
| Penthouse `PENTHOUSE` | 30 | `PH30` + thứ tự (01–02) | `PH3001`, `PH3002` | 2 |

Tên đăng nhập của tài khoản cư dân **bằng đúng số căn** (ví dụ `1205`, `PH3001`).

| Mã | Yêu cầu | Tác nhân | Thực thi |
|---|---|---|---|
| **FR-V3-01** | Xem căn hộ theo tầng: chọn tầng → lưới thẻ căn (trạng thái, số nhân khẩu, chủ hộ, số xe máy/ô tô); lọc trạng thái, tìm kiếm; bấm thẻ mở ngăn chi tiết (thành viên, phương tiện, tài khoản) với các thao tác thêm/kết thúc cư trú, đăng ký/sửa/hủy xe | ADMIN | `FrontEnd/js/explorer.js`; xem [05-UX-Research.md](05-UX-Research.md) |
| **FR-V3-02** | Một căn hộ một tài khoản; tên đăng nhập = số căn; mật khẩu tạm do hệ thống sinh (12 ký tự, trả về đúng một lần); chỉ cấp được khi căn có chủ hộ đang cư trú; cấp xong căn trống chuyển “Đang ở”; bảng Tài khoản có cột Tên đăng nhập / Căn hộ / Chủ hộ / CCCD chủ hộ / Vai trò / Kích hoạt; cấp lại mật khẩu tạm | ADMIN | `POST /api/admin/accounts` (`{canHoId}`), `POST /api/admin/accounts/{id}/reset-password`, `V2__tai_khoan_theo_can_ho.sql` |
| **FR-V3-03** | Đăng nhập lần đầu bằng mật khẩu tạm bắt buộc đổi mật khẩu: máy chủ trả HTTP 403 `PASSWORD_CHANGE_REQUIRED` cho mọi API trừ `/api/auth/me` và `/api/auth/change-password`; giao diện chuyển sang `change-password.html` | RESIDENT | `JwtAuthFilter`, `AuthService.changePassword`, `FrontEnd/change-password.html` |
| **FR-V3-04** | Quỹ đóng góp tự nguyện: chỉ ADMIN tạo/đóng quỹ (đợt `DONG_GOP`); cư dân chọn quỹ đang mở và đóng góp **nhiều lần**, mỗi lần tối thiểu **10.000 đ** (`app.fund.min-contribution`), bằng QR hoặc chuyển khoản **giả lập** (sinh mã giao dịch `SIM-…`); không lập hóa đơn quỹ hàng loạt | RESIDENT, ADMIN | `GET /api/resident/funds`, `POST /api/resident/funds/{dotThuId}/contribute`, `GET /api/resident/funds/{dotThuId}/contributions`, `V4__quy_dong_gop_tu_nguyen.sql` |
| **FR-V3-05** | Nội quy tòa nhà: ADMIN soạn (CRUD), cư dân chỉ đọc; nội dung chung sẽ bổ sung sau (hiện một dòng giữ chỗ) | ADMIN, RESIDENT | `/api/admin/rules`, `GET /api/resident/rules`, `V3__noi_quy.sql` |

## Bổ sung phiên bản 2026-12-02 (đợt 2: chuyển đi, yêu cầu xe, kiểm tra phản ánh)

Các yêu cầu dưới đây do Ban quản trị (chủ dự án) duyệt phương án ngày 02/12/2026: *“làm phương án kết hợp, mã căn làm đủ tốt là được”*. Lược đồ: `V5`–`V7` (xem [02-SDD.md](02-SDD.md)).

### Chuyển đi / trả căn — phương án kết hợp (hybrid)

Nguyên tắc: **không xóa chứng từ**. Khi một hộ chuyển đi, hệ thống kết thúc cư trú + xe, xóa tài khoản đăng nhập và đưa căn về `TRONG`, nhưng **hóa đơn và thanh toán vẫn gắn với căn hộ** (kèm bản chụp tên chủ hộ `hoa_don.ten_chu_ho` tại thời điểm đó) để đối soát và lưu trữ chứng từ. Dữ liệu cá nhân (CCCD, số điện thoại…) chỉ bị **ẩn danh** bằng một thao tác riêng của ADMIN.

| Mã | Yêu cầu | Tác nhân | Thực thi |
|---|---|---|---|
| **FR-V4-01** | Danh sách kiểm tra trước khi chuyển đi: số người đang cư trú, số xe, số yêu cầu xe chờ duyệt, tài khoản đăng nhập, **công nợ** (từng hóa đơn còn nợ + tổng). Căn không còn gì để kết thúc thì không cho chuyển đi (409) | ADMIN | `GET /api/admin/apartments/{id}/move-out-check` |
| **FR-V4-02** | Thực hiện chuyển đi: (1) nếu còn nợ thì bắt buộc `baoLuuNo=true` **và** ghi chú xác nhận ≥ 5 ký tự (không có thì 409); (2) ghi bản chụp tên chủ hộ vào hóa đơn chưa có; (3) kết thúc mọi cư trú + xe đang hiệu lực; (4) từ chối các yêu cầu xe đang chờ (`TU_CHOI`, lý do “Căn hộ đã chuyển đi”); (5) xóa tài khoản đăng nhập (JWT cũ → 401); (6) căn hộ về `TRONG`; (7) ghi hồ sơ `chuyen_di` + nhật ký kiểm toán. Ngày chuyển đi không ở tương lai và không trước ngày bắt đầu cư trú. Toàn bộ trong **một giao dịch**; cấp tài khoản + đăng ký chủ hộ mới cho căn đó vẫn dùng được | ADMIN | `POST /api/admin/apartments/{id}/move-out` |
| **FR-V4-03** | Hồ sơ chuyển đi: ngày, tên chủ hộ, nợ còn lại, xác nhận (`KHONG_NO` / `BAO_LUU_NO`) + ghi chú, số cư trú/xe/yêu cầu đã kết thúc, tài khoản đã xóa, người thực hiện, **hạn lưu trữ chứng từ** = ngày chuyển đi + `app.retention.years` (mặc định **10 năm**, căn cứ Luật Kế toán 2015, Điều 41 — nhóm cần xác nhận lại với bộ phận kế toán/pháp chế). Xem trong ngăn chi tiết căn hộ: “Lịch sử chuyển đi” | ADMIN | `GET /api/admin/move-outs?canHoId=` |
| **FR-V4-04** | Ẩn danh dữ liệu cá nhân của hộ đã chuyển đi, **không hoàn tác**: xóa CCCD, số điện thoại, email, ngày sinh, giới tính, nghề nghiệp, quê quán và đổi họ tên thành “Cư dân đã ẩn danh #id” (bỏ qua người đang cư trú ở căn khác); ẩn tên người gửi trên phản ánh cũ. Hai lý do: `HET_THOI_HAN_LUU_TRU` (chỉ khi đã qua hạn lưu trữ; thêm ẩn tên chủ hộ trên hóa đơn/thanh toán) và `YEU_CAU_NGHI_DINH_13` (yêu cầu xóa dữ liệu của chủ thể theo **Nghị định 13/2023/NĐ-CP, Điều 16**; bắt buộc ghi chú người yêu cầu/ngày nhận/hình thức; **chứng từ vẫn giữ** vì có nghĩa vụ lưu trữ kế toán) | ADMIN | `POST /api/admin/move-outs/{id}/anonymise` |
| **FR-V4-05** | Nhật ký kiểm toán (`nhat_ky_kiem_toan`): ghi chuyển đi, ẩn danh, duyệt/từ chối yêu cầu xe, kèm người thực hiện và căn hộ | ADMIN | `GET /api/admin/audit-log` |
| **FR-V4-06** | `phan_anh.nguoi_gui_id` cho phép NULL và có bản chụp `ten_nguoi_gui`, `so_can_gui`: xóa tài khoản không làm mất phản ánh; `thanh_toan.nguoi_ghi_nhan` được gỡ liên kết tương tự | — | `V5__chuyen_di_va_nhat_ky.sql` |

### Yêu cầu xe do cư dân gửi, BQL duyệt

| Mã | Yêu cầu | Tác nhân | Thực thi |
|---|---|---|---|
| **FR-V5-01** | Cư dân gửi yêu cầu **đăng ký mới / gia hạn / hủy** xe của căn mình (`yeu_cau_xe`: `DANG_KY_MOI`/`GIA_HAN`/`HUY`; trạng thái `CHO_DUYET`/`DA_DUYET`/`TU_CHOI`/`DA_HUY`). Yêu cầu chờ duyệt **không** làm đổi đăng ký xe và **không** tính phí. Mỗi căn tối đa 10 yêu cầu chờ; mỗi xe/biển số chỉ một yêu cầu chờ | RESIDENT | `GET/POST /api/resident/vehicle-requests`, `POST …/{id}/cancel` (rút lại) |
| **FR-V5-02** | **Gia hạn bắt buộc đính kèm biểu mẫu** (PDF/PNG/JPG, ≤ 2 MB, kiểm tra cả đuôi tệp lẫn chữ ký nhị phân — đổi đuôi `.exe` thành `.pdf` bị từ chối); đăng ký mới có thể đính kèm tùy chọn. Tệp lưu `yeu_cau_xe_tep` (LONGBLOB); chỉ chủ căn và ADMIN tải được | RESIDENT, ADMIN | `…/{id}/file` |
| **FR-V5-03** | BQL duyệt hoặc từ chối: **từ chối bắt buộc lý do** (≥ 5 ký tự, cư dân thấy lý do); duyệt đăng ký mới → tạo `dang_ky_xe`; duyệt hủy → kết thúc xe; duyệt gia hạn → ghi `dang_ky_xe.het_han` (+1 năm, **chỉ thông tin**, tính phí không dựa vào ngày hết hạn). Xử lý lần hai → 409. Ghi nhật ký kiểm toán. Mỗi quyết định **tự tạo thông báo trong ứng dụng cho căn hộ gửi yêu cầu** (xem FR-V5-06) | ADMIN | `GET /api/admin/vehicle-requests`, `POST …/{id}/approve`, `POST …/{id}/reject` `{lyDo}` |
| **FR-V5-04** | BQL vẫn thêm / sửa / hủy xe **trực tiếp** (không cần yêu cầu) khi cư dân nhờ; phí gửi xe chỉ tính trên xe đang hiệu lực (`den_ngay IS NULL`), tức xe đã được duyệt hoặc do BQL nhập | ADMIN | `POST/PUT/DELETE /api/admin/vehicles…` (không đổi) |
| **FR-V5-05** | Giao diện: Admin → “Phương tiện & Tiện ích” → tab **Yêu cầu xe** (thanh trạng thái có số đếm, lọc loại, tìm kiếm, nhóm theo tầng, thẻ + “Hiện thêm”); các bảng/danh sách dài (căn hộ, hóa đơn, thông báo…) phân trang phía trình duyệt “Hiển thị n / tổng · Hiện thêm · Hiện tất cả”; ngăn chi tiết căn hộ ghi lại `#people?canHoId=<id>` lên URL (tải lại trang hoặc chia sẻ liên kết vẫn mở đúng căn); huy hiệu số yêu cầu chờ duyệt trên thẻ căn và trong ngăn chi tiết (duyệt/từ chối ngay tại đó). Cư dân → “Phương tiện”: thẻ xe, Gia hạn (tải tệp), Hủy đăng ký, “Yêu cầu của tôi” | ADMIN, RESIDENT | `FrontEnd/js/vehicle-requests.js`, `resident.js` |
| **FR-V5-06** | Khi BQL **duyệt** hoặc **từ chối** một yêu cầu xe, hệ thống tự tạo một thông báo riêng cho căn hộ đó (`thong_bao` loại `CHUNG`, `can_ho_id` = căn gửi yêu cầu): nêu loại yêu cầu, biển số, giờ gửi, hiệu lực (duyệt) hoặc **lý do từ chối** và gợi ý gửi lại (từ chối). Cư dân thấy trong “Thông báo”; căn khác không thấy; BQL thấy trong danh sách thông báo. Không phát sinh thông báo khi mới chỉ gửi yêu cầu. Chuyển đi (tự động từ chối các yêu cầu còn chờ) không tạo thông báo vì tài khoản của căn hộ bị gỡ cùng lúc, không còn ai để báo | ADMIN → RESIDENT | `GET /api/resident/notifications`; `VehicleRequestNotificationTest` |

### Kiểm tra hợp lệ phản ánh

Phản ánh sai định dạng **không được lưu**; cư dân nhận lỗi tiếng Việt theo từng ô để sửa lại (thay vì bị từ chối chung chung).

| Mã | Yêu cầu | Thực thi |
|---|---|---|
| **FR-V6-01** | Biểu mẫu có cấu trúc: danh mục *, vị trí xảy ra * (`TRONG_CAN_HO`/`HANH_LANG`/`THANG_MAY`/`HAM_XE`/`SANH_CHUNG`/`KHAC`), tiêu đề * (5–200 ký tự), nội dung * (20–2000 ký tự, tối thiểu 4 từ), ngày xảy ra (tùy chọn, không ở tương lai, không quá 365 ngày trước) | `PhanAnhRequest`, `FeedbackValidator`, `V7__phan_anh_co_cau_truc.sql` |
| **FR-V6-02** | Sai → HTTP **422** `{status, error, message, path, errors:[{field, code, message}]}`, mỗi ô một lý do; không lưu gì | `ValidationApiException`, `GlobalExceptionHandler` |
| **FR-V6-03** | Quy tắc chống rác (dựa trên luật, giải thích được): ký tự lặp (tiêu đề ≥ 6, nội dung ≥ 8 lần liên tiếp), từ lặp (một từ lặp ≥ 4 lần liên tiếp hoặc chiếm ≥ 50% nội dung), quá ít chữ cái khác nhau (< 5), tiêu đề chỉ gồm số/ký hiệu, quá nhiều đường dẫn (tối đa 1 trong nội dung, 0 trong tiêu đề), trùng nội dung trong 24 giờ | `FeedbackValidator`, `CommunicationService` |
| **FR-V6-04** | Giới hạn tần suất: tối đa `app.feedback.rate-limit-max` (5) phản ánh / `app.feedback.rate-window-minutes` (10) phút / tài khoản; vượt → **429** | `CommunicationService` |
| **FR-V6-05** | Điểm mở rộng *tùy chọn* cho bộ lọc nội dung bằng AI/LLM: interface `FeedbackAiScreener`, **không có bản cài đặt mặc định** (không gọi dịch vụ ngoài, không gửi dữ liệu cư dân ra ngoài). Khi nhóm đăng ký một bean, kết quả từ chối được trả về theo cùng định dạng 422 | `FeedbackAiScreener` |

### Cấu hình mới

| Biến môi trường | Mặc định | Ý nghĩa |
|---|---|---|
| `RETENTION_YEARS` | 10 | số năm lưu chứng từ sau chuyển đi |
| `VEHICLE_REQUEST_MAX_FILE_BYTES` | 2097152 | dung lượng tối đa tệp biểu mẫu |
| `FEEDBACK_RATE_LIMIT_MAX` / `FEEDBACK_RATE_WINDOW_MINUTES` | 5 / 10 | giới hạn gửi phản ánh |

### Điểm còn mở / giới hạn đã biết
- `dang_ky_xe.het_han` chỉ để thông tin; hệ thống chưa tự hủy xe quá hạn và phí gửi xe không phụ thuộc ngày này.
- Ẩn danh theo hạn lưu trữ là thao tác thủ công của ADMIN (chưa có tác vụ định kỳ); thời hạn 10 năm và cách xử lý yêu cầu xóa dữ liệu cần được pháp chế/kế toán xác nhận trước khi dùng thật. Cơ sở dữ liệu sẽ được nhóm bạn thiết kế lại sau nên lược đồ này là bản đủ dùng cho đồ án.
- Cư dân chưa nhận thông báo tự động khi yêu cầu được duyệt/từ chối (chỉ xem trạng thái trong “Yêu cầu của tôi”).
- Tệp biểu mẫu lưu trong CSDL (≤ 2 MB) để đơn giản hóa triển khai Docker; quy mô lớn nên chuyển sang kho đối tượng.


---

*Hết SRS. Thiết kế chi tiết xem [02-SDD.md](02-SDD.md).*
