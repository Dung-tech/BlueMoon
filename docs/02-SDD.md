# SDD — Tài liệu thiết kế phần mềm BlueMoon

**Phiên bản:** 1.0 — 30/11/2026 (Asia/Bangkok)  
**Tương ứng SRS:** [01-SRS.md](01-SRS.md)  
**Nguồn sự thật lược đồ:** `Backend/src/main/resources/db/migration/V1__init.sql` (13 bảng, MySQL 8, utf8mb4, UTC)

---

## 1. Mục đích

Tài liệu mô tả kiến trúc, mô hình dữ liệu, các lớp miền/dịch vụ, tương tác thời gian chạy và giao diện REST/Frontend đúng như mã nguồn đã triển khai — không thêm thành phần “dự kiến nhưng chưa có”.

---

## 2. Kiến trúc hệ thống 3 lớp

```mermaid
flowchart TB
  subgraph Presentation["Lớp trình bày"]
    Browser["Trình duyệt<br/>login.html · admin.html · resident.html"]
    FE["FrontEnd tĩnh<br/>HTML / CSS / JS ES6"]
    Nginx["Nginx 1.27-alpine :80<br/>host :3000"]
    Browser --> FE --> Nginx
  end

  subgraph Application["Lớp ứng dụng — Spring Boot 3.5.16 / Java 25 LTS"]
    Web["web: Auth · Health · ApartmentAdmin · PeopleAdmin<br/>BillingAdmin · OperationsAdmin · Resident"]
    Sec["security: JwtAuthFilter · JwtService · AppUserDetailsService"]
    Svc["service: Auth · Apartment · People · Billing<br/>Vehicle · Communication · Stats · ExcelExport · ResidentPortal"]
    Repo["repository: Spring Data JPA 13 repository"]
    Web --> Svc
    Sec --> Svc
    Svc --> Repo
  end

  subgraph Data["Lớp dữ liệu"]
    Flyway["Flyway V1__init.sql"]
    JPA["Hibernate ddl-auto=validate"]
    MySQL["MySQL 8.0 · bluemoon_db<br/>host :3307 / nội bộ :3306"]
    Vol[("volume bluemoon-mysql-data")]
    Repo --> JPA
    Flyway --> MySQL
    JPA --> MySQL
    MySQL --> Vol
  end

  Nginx -->|"/api/* · /swagger-ui · /v3/api-docs · /actuator/health"| Web
```

**Nguyên tắc đã cài đặt:**

- Frontend **không** chứa bí mật; JWT lưu `localStorage` (`bm_token`, `bm_user`) và gửi qua `Authorization: Bearer`.
- Nginx reverse-proxy cùng origin nên trình duyệt không cần gọi thẳng cổng 8080 (trừ khi mở Swagger trực tiếp).
- Lớp service chứa toàn bộ nghiệp vụ (lập hóa đơn, thanh toán, chủ hộ duy nhất, tính tiền tiện ích). Controller chỉ ủy quyền và kiểm tra đầu vào (`@Valid`).
- `spring.jpa.open-in-view=false`. Thời điểm JDBC/Hibernate = UTC.

### 2.1 Sơ đồ triển khai Docker

Ba service trong `docker-compose.yml`, mạng mặc định của Compose, `restart: unless-stopped`:

```mermaid
flowchart LR
  User["Người dùng / máy HH315"]

  subgraph Host["Máy chủ Docker Desktop"]
    subgraph FECtn["container bluemoon-frontend"]
      NGX["nginx:1.27-alpine<br/>health: wget login.html"]
    end
    subgraph BECtn["container bluemoon-backend"]
      JAR["eclipse-temurin:25-jre<br/>app.jar · user 1001<br/>health: curl /actuator/health"]
    end
    subgraph DBCtn["container bluemoon-mysql"]
      MY["mysql:8.0<br/>utf8mb4_unicode_ci · TZ=UTC<br/>health: mysqladmin ping"]
    end
    VOL[("named volume<br/>bluemoon-mysql-data")]
  end

  User -->|":3000 → 80"| NGX
  User -->|":8080 → 8080"| JAR
  User -->|":3307 → 3306"| MY
  NGX -->|"proxy backend:8080"| JAR
  JAR -->|"jdbc:mysql://mysql:3306/bluemoon_db"| MY
  MY --> VOL
  JAR -.->|depends_on mysql healthy| MY
  NGX -.->|depends_on backend healthy| JAR
```

**Build:**

- Backend: multi-stage `maven:3.9-eclipse-temurin-25` → `eclipse-temurin:25-jre`, `JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=UTC -Dfile.encoding=UTF-8"`.
- Frontend: copy `index.html`, `login.html`, `admin.html`, `resident.html`, `css/`, `js/`, `nginx.conf`.
- Biến môi trường bắt buộc lấy từ `.env` (mẫu `.env.example`): `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`, `JWT_SECRET` (≥ 32 ký tự). Cổng host mặc định 3000 / 8080 / 3307.

---

## 3. Mô hình dữ liệu

### 3.1 ERD — 13 bảng khớp `V1__init.sql`

Tên bảng/cột, kiểu và ràng buộc dưới đây lấy nguyên từ script Flyway (không suy diễn). Cột kiểm toán `created_at`, `updated_at` (`DATETIME(6)`) có trên mọi bảng, kế thừa từ lớp `Auditable` phía JPA.

```mermaid
erDiagram
  CAN_HO ||--o{ CU_TRU : "cu_tru.can_ho_id"
  CU_DAN ||--o{ CU_TRU : "cu_tru.cu_dan_id"
  CAN_HO ||--o{ DANG_KY_XE : "dang_ky_xe.can_ho_id"
  CU_DAN ||--o{ DANG_KY_XE : "dang_ky_xe.cu_dan_id"
  CU_DAN ||--o| TAI_KHOAN : "tai_khoan.cu_dan_id"
  CAN_HO ||--o{ THONG_BAO : "thong_bao.can_ho_id"
  TAI_KHOAN ||--o{ THONG_BAO : "thong_bao.nguoi_tao_id"
  CAN_HO ||--o{ PHAN_ANH : "phan_anh.can_ho_id"
  TAI_KHOAN ||--o{ PHAN_ANH : "phan_anh.nguoi_gui_id"
  CAN_HO ||--o{ HOA_DON : "hoa_don.can_ho_id"
  DOT_THU ||--o{ HOA_DON : "hoa_don.dot_thu_id"
  HOA_DON ||--o{ CHI_TIET_HOA_DON : "chi_tiet_hoa_don.hoa_don_id"
  KHOAN_THU ||--o{ CHI_TIET_HOA_DON : "chi_tiet_hoa_don.khoan_thu_id"
  CHI_SO_TIEN_ICH ||--o{ CHI_TIET_HOA_DON : "chi_tiet_hoa_don.chi_so_id"
  CAN_HO ||--o{ CHI_SO_TIEN_ICH : "chi_so_tien_ich.can_ho_id"
  DOT_THU ||--o{ CHI_SO_TIEN_ICH : "chi_so_tien_ich.dot_thu_id"
  HOA_DON ||--o{ THANH_TOAN : "thanh_toan.hoa_don_id"
  TAI_KHOAN ||--o{ THANH_TOAN : "thanh_toan.nguoi_ghi_nhan_id"

  CAN_HO {
    BIGINT id PK
    VARCHAR_20 so_can UK
    INT tang "CHECK 1..30"
    DECIMAL_8_2 dien_tich "CHECK > 0"
    VARCHAR_20 loai_can "KIOT DICH_VU CAN_HO PENTHOUSE"
    VARCHAR_20 trang_thai "TRONG DANG_O CHO_THUE"
    VARCHAR_255 ghi_chu
  }

  CU_DAN {
    BIGINT id PK
    VARCHAR_100 ho_ten
    DATE ngay_sinh
    VARCHAR_10 gioi_tinh "NAM NU KHAC"
    VARCHAR_20 cccd UK
    VARCHAR_20 so_dien_thoai
    VARCHAR_120 email
    VARCHAR_100 nghe_nghiep
    VARCHAR_150 que_quan
  }

  CU_TRU {
    BIGINT id PK
    BIGINT cu_dan_id FK
    BIGINT can_ho_id FK
    BIT la_chu_ho
    VARCHAR_20 quan_he_chu_ho "CHU_HO VO_CHONG CON BO_ME ANH_CHI_EM NGUOI_THUE KHAC"
    VARCHAR_20 loai_cu_tru "THUONG_TRU TAM_TRU TAM_VANG"
    DATE tu_ngay
    DATE den_ngay
    VARCHAR_255 ghi_chu
    BIGINT chu_ho_hieu_luc UK "GENERATED"
  }

  DANG_KY_XE {
    BIGINT id PK
    BIGINT can_ho_id FK
    BIGINT cu_dan_id FK
    VARCHAR_20 bien_so
    VARCHAR_20 loai_xe "XE_MAY O_TO"
    VARCHAR_60 hang_xe
    VARCHAR_30 mau_xe
    DATE tu_ngay
    DATE den_ngay
    VARCHAR_20 bien_so_hieu_luc UK "GENERATED"
  }

  TAI_KHOAN {
    BIGINT id PK
    VARCHAR_50 ten_dang_nhap UK
    VARCHAR_100 mat_khau_hash "BCrypt"
    VARCHAR_100 ho_ten
    VARCHAR_120 email
    VARCHAR_20 vai_tro "ADMIN RESIDENT"
    BIT kich_hoat
    BIGINT cu_dan_id UK_FK
    DATETIME lan_dang_nhap_cuoi
  }

  THONG_BAO {
    BIGINT id PK
    VARCHAR_200 tieu_de
    VARCHAR_4000 noi_dung
    VARCHAR_20 loai "CHUNG THU_PHI KHAN_CAP SU_KIEN"
    BIGINT can_ho_id FK "NULL = toàn tòa"
    BIGINT nguoi_tao_id FK
  }

  PHAN_ANH {
    BIGINT id PK
    VARCHAR_200 tieu_de
    VARCHAR_4000 noi_dung
    VARCHAR_20 danh_muc "KY_THUAT VE_SINH AN_NINH THU_PHI KHAC"
    VARCHAR_20 trang_thai "MOI DANG_XU_LY DA_XU_LY TU_CHOI"
    VARCHAR_4000 phan_hoi
    BIGINT can_ho_id FK
    BIGINT nguoi_gui_id FK
  }

  DOT_THU {
    BIGINT id PK
    VARCHAR_30 ma_dot UK
    VARCHAR_150 ten
    VARCHAR_20 loai "HANG_THANG DONG_GOP"
    DATE tu_ngay
    DATE den_ngay
    DATE han_nop
    VARCHAR_20 trang_thai "MO DONG"
  }

  KHOAN_THU {
    BIGINT id PK
    VARCHAR_30 ma UK
    VARCHAR_150 ten
    VARCHAR_20 loai "DICH_VU QUAN_LY GUI_XE DIEN NUOC INTERNET DONG_GOP"
    VARCHAR_20 cach_tinh "THEO_M2 THEO_XE THEO_CHI_SO CO_DINH TU_NGUYEN"
    DECIMAL_15_2 don_gia
    VARCHAR_30 don_vi
    BIT bat_buoc
    BIT kich_hoat
    VARCHAR_500 mo_ta
  }

  CHI_SO_TIEN_ICH {
    BIGINT id PK
    BIGINT can_ho_id FK
    BIGINT dot_thu_id FK
    VARCHAR_20 loai "DIEN NUOC INTERNET"
    DECIMAL_12_2 chi_so_cu
    DECIMAL_12_2 chi_so_moi
    DECIMAL_15_2 so_tien
    VARCHAR_50 ma_hoa_don_ncc
    VARCHAR_255 ghi_chu
  }

  HOA_DON {
    BIGINT id PK
    VARCHAR_40 ma_hoa_don UK
    BIGINT can_ho_id FK
    BIGINT dot_thu_id FK
    DECIMAL_15_2 tong_tien
    DECIMAL_15_2 da_thanh_toan
    VARCHAR_20 trang_thai "CHUA_NOP NOP_MOT_PHAN DA_NOP"
    DATE han_nop
    VARCHAR_255 ghi_chu
  }

  CHI_TIET_HOA_DON {
    BIGINT id PK
    BIGINT hoa_don_id FK
    BIGINT khoan_thu_id FK
    BIGINT chi_so_id FK
    VARCHAR_255 mo_ta
    DECIMAL_12_2 so_luong
    DECIMAL_15_2 don_gia
    DECIMAL_15_2 thanh_tien
  }

  THANH_TOAN {
    BIGINT id PK
    BIGINT hoa_don_id FK
    DECIMAL_15_2 so_tien
    VARCHAR_20 phuong_thuc "TIEN_MAT CHUYEN_KHOAN QR"
    VARCHAR_60 ma_giao_dich UK
    VARCHAR_100 nguoi_nop
    BIGINT nguoi_ghi_nhan_id FK
    DATETIME thoi_diem
    VARCHAR_255 ghi_chu
  }
```

`chi_so_tien_ich` được tạo **trước** `hoa_don` / `chi_tiet_hoa_don` trong file migration vì dòng hóa đơn tham chiếu chỉ số (comment trong `V1__init.sql`). Unique kép: `uk_chi_so (can_ho_id, dot_thu_id, loai)`, `uk_hoa_don_can_dot (can_ho_id, dot_thu_id)`.

### 3.2 Ràng buộc chính

**Một chủ hộ hiệu lực mỗi căn.** Cột sinh

`chu_ho_hieu_luc BIGINT GENERATED ALWAYS AS (IF(la_chu_ho = 1 AND den_ngay IS NULL, can_ho_id, NULL)) STORED`

và `UNIQUE (chu_ho_hieu_luc)`. Nhiều giá trị `NULL` không xung đột, nên một căn có thể có nhiều cư trú đã kết thúc từng là chủ hộ. `PeopleService` kiểm tra thêm trước khi ghi và yêu cầu `laChuHo` khớp `quanHeChuHo == CHU_HO`.

**Biển số hiệu lực duy nhất.**

`bien_so_hieu_luc VARCHAR(20) GENERATED ALWAYS AS (IF(den_ngay IS NULL, bien_so, NULL)) STORED`

và `UNIQUE (bien_so_hieu_luc)`. Xe đã hết hạn không chặn biển số được đăng ký lại.

**Cascade / Restrict / Set Null** (đúng clause trong SQL; chỗ không ghi `ON DELETE` thì MySQL dùng `RESTRICT`):

| Khóa ngoại | ON DELETE |
|---|---|
| `chi_tiet_hoa_don.hoa_don_id` | `CASCADE` |
| `thanh_toan.hoa_don_id` | `CASCADE` |
| `thong_bao.can_ho_id` | `CASCADE` |
| `chi_tiet_hoa_don.chi_so_id` | `SET NULL` |
| `thanh_toan.nguoi_ghi_nhan_id` | `SET NULL` |
| `thong_bao.nguoi_tao_id` | `SET NULL` |
| `tai_khoan.cu_dan_id` | `SET NULL` |
| Các FK còn lại (`cu_tru`, `dang_ky_xe`, `hoa_don.can_ho_id` / `dot_thu_id`, `phan_anh`, `chi_so_tien_ich`, `chi_tiet_hoa_don.khoan_thu_id`, `phan_anh.nguoi_gui_id`, …) | `RESTRICT` (mặc định) |

Hệ quả nghiệp vụ đã cài ở tầng service: không xóa căn hộ còn cư dân hiệu lực; không xóa hóa đơn đã có thanh toán (dù FK thanh toán là CASCADE, service chặn trước).

**Một số CHECK khác:** `can_ho.tang BETWEEN 1 AND 30`; `den_ngay >= tu_ngay` trên `cu_tru` và `dot_thu`; `chi_so_moi >= chi_so_cu`; `so_tien` thanh toán `> 0`; `don_gia` khoản thu `>= 0`.

---

## 4. Class Diagram — tầng Domain và Service

```mermaid
classDiagram
  class Auditable {
    LocalDateTime createdAt
    LocalDateTime updatedAt
  }

  Auditable <|-- CanHo
  Auditable <|-- CuDan
  Auditable <|-- CuTru
  Auditable <|-- DangKyXe
  Auditable <|-- TaiKhoan
  Auditable <|-- ThongBao
  Auditable <|-- PhanAnh
  Auditable <|-- DotThu
  Auditable <|-- KhoanThu
  Auditable <|-- ChiSoTienIch
  Auditable <|-- HoaDon
  Auditable <|-- ChiTietHoaDon
  Auditable <|-- ThanhToan

  class CanHo {
    Long id
    String soCan
    Integer tang
    BigDecimal dienTich
    LoaiCan loaiCan
    TrangThai trangThai
  }
  class HoaDon {
    String maHoaDon
    BigDecimal tongTien
    BigDecimal daThanhToan
    TrangThai trangThai
    BigDecimal getConNo()
    void capNhatTrangThai()
  }
  class TaiKhoan {
    String tenDangNhap
    String matKhauHash
    VaiTro vaiTro
    boolean kichHoat
  }

  CanHo "1" --> "*" CuTru
  CuDan "1" --> "*" CuTru
  CanHo "1" --> "*" DangKyXe
  CanHo "1" --> "*" HoaDon
  DotThu "1" --> "*" HoaDon
  HoaDon "1" --> "*" ChiTietHoaDon
  KhoanThu "1" --> "*" ChiTietHoaDon
  HoaDon "1" --> "*" ThanhToan
  CuDan "0..1" --> "0..1" TaiKhoan

  class ApartmentService {
    +search(...)
    +create(CanHoRequest)
    +expectedType(int) LoaiCan
  }
  class PeopleService {
    +createResidency(CuTruRequest)
    +endResidency(...)
    +createResidentAccount(...)
  }
  class BillingService {
    +generateInvoices(dotThuId) GenerateResult
    +buildInvoice(...) HoaDon
    +recordPayment(ThanhToanRequest, Long)
    +tinhTienTienIch(...)
  }
  class AuthService {
    +login(LoginRequest) LoginResponse
    +changePassword(...)
  }
  class VehicleService
  class CommunicationService
  class StatsService {
    +overview() Overview
  }
  class ExcelExportService
  class ResidentPortalService
  class JwtService {
    +generate(AppUser) String
    +validateAndGetUsername(String)
  }

  BillingService --> HoaDon
  BillingService --> KhoanThu
  BillingService --> ChiSoTienIch
  BillingService --> DangKyXe
  ApartmentService --> CanHo
  PeopleService --> CuDan
  PeopleService --> CuTru
  AuthService --> TaiKhoan
  AuthService --> JwtService
  StatsService --> HoaDon
  ResidentPortalService --> CanHo
```

Package thực tế: `com.bluemoon.domain`, `com.bluemoon.service`, `com.bluemoon.security`, `com.bluemoon.web.*`, `com.bluemoon.repository`, `com.bluemoon.dto`, `com.bluemoon.config`, `com.bluemoon.exception`.

---

## 5. Sequence Diagrams

### 5.1 Đăng nhập JWT và kiểm tra RBAC

```mermaid
sequenceDiagram
  actor U as Người dùng
  participant FE as Nginx + login.js / api.js
  participant Auth as AuthController
  participant AS as AuthService
  participant AM as AuthenticationManager
  participant JWT as JwtService
  participant F as JwtAuthFilter
  participant API as ApartmentAdminController

  U->>FE: POST /api/auth/login {username, password}
  FE->>Auth: ủy quyền
  Auth->>AS: login(req)
  AS->>AM: authenticate(username, password)
  alt Sai mật khẩu
    AM-->>U: 401 Sai tên đăng nhập hoặc mật khẩu
  else Thành công
    AS->>JWT: generate(uid, role, sub)
    AS-->>FE: {token, tokenType: Bearer, expiresIn, user}
    FE-->>U: lưu bm_token, chuyển admin.html hoặc resident.html
  end

  U->>FE: GET /api/admin/apartments + Authorization Bearer
  FE->>F: filter
  F->>JWT: validateAndGetUsername(token)
  alt Không token / token giả / hết hạn
    F-->>U: 401 Chưa đăng nhập hoặc token không hợp lệ
  else Token hợp lệ, role = RESIDENT
    F-->>U: 403 Bạn không có quyền truy cập
  else Token hợp lệ, role = ADMIN
    F->>API: đã đặt SecurityContext
    API-->>U: 200 danh sách căn hộ
  end
```

### 5.2 Sinh hóa đơn đợt thu (tích hợp phí xe và chỉ số tiện ích)

```mermaid
sequenceDiagram
  actor A as ADMIN
  participant API as BillingAdminController
  participant BS as BillingService
  participant DT as DotThuRepository
  participant CH as CanHoRepository
  participant HD as HoaDonRepository
  participant KT as KhoanThuRepository
  participant XE as DangKyXeRepository
  participant CS as ChiSoTienIchRepository

  A->>API: POST /api/admin/invoices/generate {dotThuId}
  API->>BS: generateInvoices(dotThuId)
  BS->>DT: lấy đợt thu
  alt trang_thai = DONG
    BS-->>A: 400 Đợt thu đã đóng, không thể lập thêm hóa đơn
  else trang_thai = MO
    BS->>KT: khoản thu kich_hoat = true
    BS->>CH: căn trang_thai ≠ TRONG
    loop Mỗi căn đang dùng
      BS->>HD: existsByCanHoIdAndDotThuId?
      alt Đã có hóa đơn
        BS-->>BS: soBoQua++
      else Chưa có
        alt Đợt HANG_THANG
          BS->>BS: dòng THEO_M2 (diện tích × đơn giá)
          BS->>XE: countByCanHoIdAndLoaiXeAndDenNgayIsNull
          BS->>BS: dòng THEO_XE nếu số xe > 0
          BS->>CS: findByCanHoIdAndDotThuId
          BS->>BS: dòng tiện ích (số tiền từ chỉ số)
        else Đợt DONG_GOP
          BS->>BS: dòng khoản loại DONG_GOP (mức gợi ý)
        end
        BS->>HD: save(maHoaDon = HD-maDot-soCan)
        BS-->>BS: soHoaDonTao++, cộng tong_tien
      end
    end
    BS-->>A: GenerateResult {dotThuId, soHoaDonTao, soBoQua, total}
  end
```

### 5.3 Ghi nhận thanh toán: `CHUA_NOP` → `NOP_MOT_PHAN` → `DA_NOP`

```mermaid
sequenceDiagram
  actor A as ADMIN
  participant API as BillingAdminController
  participant BS as BillingService
  participant HD as HoaDon
  participant TT as ThanhToanRepository

  A->>API: POST /api/admin/payments {hoaDonId, soTien, phuongThuc, maGiaoDich?}
  API->>BS: recordPayment(req, currentUserId)
  BS->>HD: tải hóa đơn
  alt trangThai = DA_NOP
    BS-->>A: 409 Hóa đơn đã được thanh toán đủ
  else soTien > conNo
    BS-->>A: 400 Số tiền vượt quá số còn nợ
  else maGiaoDich đã tồn tại
    BS-->>A: 409 Mã giao dịch đã tồn tại
  else Hợp lệ
    BS->>HD: daThanhToan += soTien
    BS->>HD: capNhatTrangThai()
    Note over HD: daThanhToan = 0 → CHUA_NOP<br/>0 < daThanhToan < tongTien → NOP_MOT_PHAN<br/>daThanhToan ≥ tongTien → DA_NOP
    BS->>TT: save (thoiDiem UTC, nguoiGhiNhan)
    BS-->>A: 201 ThanhToanRes (kèm trangThaiHoaDon)
  end
```

Logic `capNhatTrangThai()` nằm trực tiếp trên entity `HoaDon` và được kiểm thử đơn vị bởi `HoaDonStatusTest`.

---

## 6. Activity Diagram — quy trình quản lý thu phí hàng tháng

```mermaid
flowchart TD
  Start([Bắt đầu kỳ thu tháng]) --> OpenDot[ADMIN tạo hoặc mở đợt thu HANG_THANG<br/>maDot, tuNgay, denNgay, hanNop, trạng thái MO]
  OpenDot --> Fees{Danh mục khoản thu đã đúng?}
  Fees -->|Chưa| EditFees[Thêm/sửa khoản thu<br/>PHI_DICH_VU, PHI_QUAN_LY, GUI_XE_*, TIEN_*]
  EditFees --> Fees
  Fees -->|Rồi| PrepV2[Cập nhật xe hiệu lực<br/>và nhập chỉ số điện/nước/internet theo căn]
  PrepV2 --> Gen[POST /api/admin/invoices/generate]
  Gen --> Closed{Đợt còn MO?}
  Closed -->|Không| StopGen[Dừng - HTTP 400]
  Closed -->|Có| Built[Hóa đơn cho từng căn ≠ TRONG<br/>kèm phí m², phí xe, tiện ích]
  Built --> Notify[Gửi thông báo loại THU_PHI<br/>toàn tòa hoặc theo căn]
  Notify --> PayLoop[Cư dân đến nộp tại BQT]
  PayLoop --> Record[ADMIN POST /api/admin/payments]
  Record --> Status{Trạng thái hóa đơn?}
  Status -->|CHUA_NOP / NOP_MOT_PHAN| Remind[Theo dõi còn nợ trên Tổng quan<br/>hoặc xuất Excel]
  Remind --> PayLoop
  Status -->|DA_NOP| More{Còn hộ chưa đủ?}
  More -->|Có| PayLoop
  More -->|Không / hết hạn nộp| CloseDot[Tùy chọn đóng đợt trang_thai = DONG]
  CloseDot --> Stats[Xem /api/admin/stats/overview<br/>và xuất hoa-don.xlsx / thanh-toan.xlsx]
  Stats --> End([Kết thúc kỳ thu])
  StopGen --> End
```

Đợt đóng góp tự nguyện (`DONG_GOP`, ví dụ `DG-NGHEO-2026`) đi cùng quy trình nhưng `buildInvoice` chỉ thêm khoản loại `DONG_GOP`, không tính phí tháng và tiện ích.

---

## 7. Bảng REST API thực tế theo controller

Mọi đường dẫn đều tương đối với backend `:8080` (hoặc qua Nginx `:3000`). JSON lỗi thống nhất. `POST` tạo tài nguyên trả **201**, `DELETE` thành công trả **204**.

### HealthController — công khai

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| GET | `/api/health` | `{ status: "UP", service: "bluemoon-backend", time }` |

`GET /actuator/health` và `GET /actuator/info` do Spring Actuator (permitAll; health không hiện chi tiết).

### AuthController — `/api/auth`

| Phương thức | Đường dẫn | Auth | Mô tả |
|---|---|---|---|
| POST | `/api/auth/login` | Công khai | Body `username`, `password` → JWT |
| GET | `/api/auth/me` | Đăng nhập | Thông tin tài khoản hiện tại |
| POST | `/api/auth/change-password` | Đăng nhập | Body `currentPassword`, `newPassword` |

### ApartmentAdminController — `/api/admin/apartments` (ADMIN)

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| GET | `/api/admin/apartments` | Query tùy chọn: `tang`, `loaiCan`, `trangThai`, `q` |
| GET | `/api/admin/apartments/{id}` | Chi tiết + nhân khẩu hiệu lực + xe hiệu lực |
| POST | `/api/admin/apartments` | Tạo căn |
| PUT | `/api/admin/apartments/{id}` | Sửa căn |
| DELETE | `/api/admin/apartments/{id}` | Xóa (chặn nếu còn cư dân hiệu lực) |

### PeopleAdminController — `/api/admin` (ADMIN)

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| GET | `/api/admin/residents` | Query `q` |
| GET | `/api/admin/residents/{id}` | Chi tiết cư dân |
| POST | `/api/admin/residents` | Tạo cư dân |
| PUT | `/api/admin/residents/{id}` | Sửa cư dân |
| DELETE | `/api/admin/residents/{id}` | Xóa cư dân |
| GET | `/api/admin/residencies` | Query `canHoId`, `loai`, `active` (mặc định `true`) |
| POST | `/api/admin/residencies` | Thêm cư trú |
| PUT | `/api/admin/residencies/{id}` | Sửa cư trú |
| POST | `/api/admin/residencies/{id}/end` | Kết thúc cư trú (`denNgay`) |
| GET | `/api/admin/accounts` | Danh sách tài khoản |
| POST | `/api/admin/accounts` | Cấp tài khoản theo căn hộ — body `{canHoId}`; trả về mật khẩu tạm một lần |
| POST | `/api/admin/accounts/{id}/reset-password` | Cấp lại mật khẩu tạm cho tài khoản cư dân |

### BillingAdminController — `/api/admin` (ADMIN)

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| GET / POST | `/api/admin/fees` | Danh sách / tạo khoản thu |
| PUT / DELETE | `/api/admin/fees/{id}` | Sửa / xóa khoản thu |
| GET / POST | `/api/admin/periods` | Danh sách / tạo đợt thu |
| PUT / DELETE | `/api/admin/periods/{id}` | Sửa / xóa đợt thu |
| GET | `/api/admin/invoices` | Query `dotThuId`, `trangThai`, `canHoId` |
| GET | `/api/admin/invoices/{id}` | Chi tiết kèm dòng |
| POST | `/api/admin/invoices/generate` | Body `dotThuId` — lập hàng loạt |
| DELETE | `/api/admin/invoices/{id}` | Xóa nếu chưa có thanh toán |
| GET | `/api/admin/payments` | Query `hoaDonId`, `canHoId` |
| POST | `/api/admin/payments` | Ghi nhận thanh toán |
| GET / POST | `/api/admin/utility-readings` | Query `dotThuId`, `canHoId` |
| PUT / DELETE | `/api/admin/utility-readings/{id}` | Sửa / xóa chỉ số |

### OperationsAdminController — `/api/admin` (ADMIN)

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| GET / POST | `/api/admin/vehicles` | Query `canHoId`, `active` (mặc định `true`) |
| PUT | `/api/admin/vehicles/{id}` | Sửa đăng ký xe |
| POST | `/api/admin/vehicles/{id}/end` | Hết hiệu lực |
| GET / POST | `/api/admin/notifications` | Danh sách / gửi thông báo |
| DELETE | `/api/admin/notifications/{id}` | Xóa thông báo |
| GET | `/api/admin/feedback` | Query `trangThai` |
| PUT | `/api/admin/feedback/{id}` | Cập nhật trạng thái / phản hồi |
| GET | `/api/admin/stats/overview` | Thống kê tổng quan |
| GET | `/api/admin/export/invoices` | Query `dotThuId` — file `hoa-don.xlsx` |
| GET | `/api/admin/export/payments` | File `thanh-toan.xlsx` |

Content-Type xuất Excel: `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`.

### ResidentController — `/api/resident` (RESIDENT hoặc ADMIN)

| Phương thức | Đường dẫn | Mô tả |
|---|---|---|
| GET | `/api/resident/apartment` | Căn + nhân khẩu + xe của tài khoản |
| GET | `/api/resident/invoices` | Hóa đơn kèm dòng, chỉ đúng căn |
| GET | `/api/resident/invoices/{id}` | Chi tiết; 403 nếu không thuộc căn mình |
| GET | `/api/resident/payments` | Lịch sử thanh toán của căn |
| GET | `/api/resident/vehicles` | Xe hiệu lực của căn |
| GET | `/api/resident/notifications` | Thông báo toàn tòa + đúng căn |
| GET | `/api/resident/feedback` | Phản ánh do chính tài khoản gửi |
| POST | `/api/resident/feedback` | Gửi phản ánh (trạng thái ban đầu `MOI`) |

OpenAPI: `GET /v3/api-docs`, UI `/swagger-ui.html` (công khai; muốn thử API đã bảo vệ thì bấm Authorize và dán JWT).

---

## 8. Cấu trúc Frontend HTML/CSS/JS thuần

```
FrontEnd/
├── Dockerfile              # nginx:1.27-alpine
├── nginx.conf              # static + proxy /api, /swagger-ui, /v3/api-docs, /actuator/health
├── index.html              # điểm vào, chuyển tới trang phù hợp
├── login.html              # form đăng nhập + nút điền sẵn admin / 1205 / 603
├── admin.html              # vỏ trang Ban quản trị, nạp js/admin.js
├── resident.html           # vỏ trang Cư dân, nạp js/resident.js
├── css/style.css           # giao diện dùng chung
└── js/
    ├── api.js              # fetch JSON + download Excel, gắn Bearer, xử lý 401
    ├── auth.js             # requireRole, điều hướng theo vai trò
    ├── ui.js               # shell sidebar, bảng, modal, toast, nhãn enum tiếng Việt
    ├── login.js            # gọi POST /api/auth/login
    ├── admin.js            # 7 màn hình ADMIN
    └── resident.js         # 4 màn hình RESIDENT
```

Luồng trình bày: `shell()` trong `ui.js` dựng sidebar + `#view`; hash URL (`#overview`, `#apartments`, …) chọn màn hình. Không dùng framework, không có `package.json` / Node build. Mọi gọi API đi qua `api()` / `download()` trong `api.js` (`API_BASE` mặc định rỗng — cùng origin).

**7 màn hình ADMIN** (`admin.js` `NAV`): Tổng quan, Căn hộ, Cư dân & Cư trú, Khoản thu & Đợt thu, Hóa đơn & Thanh toán, Phương tiện & Tiện ích, Thông báo & Phản ánh. Nút đổi mật khẩu và đăng xuất nằm trên thanh công cụ chung.

**4 màn hình RESIDENT** (`resident.js` `NAV`): Thông tin căn hộ, Hóa đơn & Thanh toán, Phương tiện, Thông báo & Phản ánh.

---

## Bổ sung phiên bản 2026-12-02

**Lược đồ (Flyway, chỉ thêm file mới, không sửa V1):**

| Migration | Nội dung |
|---|---|
| `V2__tai_khoan_theo_can_ho.sql` | `tai_khoan.can_ho_id` (FK → `can_ho`, `UNIQUE`) và `must_change_password`; backfill từ chủ hộ đang cư trú; đổi `ten_dang_nhap` của các tài khoản cư dân hiện có thành số căn |
| `V3__noi_quy.sql` | bảng `noi_quy(id, tieu_de, noi_dung, thu_tu, hieu_luc, …)` + một dòng giữ chỗ |
| `V4__quy_dong_gop_tu_nguyen.sql` | dọn hóa đơn quỹ cũ lập hàng loạt: xóa hóa đơn quỹ chưa có đồng nào; hóa đơn có đóng góp được đưa về đúng số đã đóng (`DA_NOP`) |

**Quỹ đóng góp:** dùng lại `dot_thu` (loại `DONG_GOP`, trạng thái `MO`) và `khoan_thu` loại `DONG_GOP`. Mỗi cặp (căn hộ, đợt) có **một** hóa đơn (`uk_hoa_don_can_dot`) cộng dồn mỗi lần đóng thành một dòng chi tiết và một `thanh_toan` (phương thức `QR`/`CHUYEN_KHOAN`, mã `SIM-yyyyMMddHHmmss-XXXXXX`). `BillingService.generateInvoices` từ chối đợt `DONG_GOP`.

**Mật khẩu tạm / đổi mật khẩu lần đầu:** `PasswordGenerator` sinh mật khẩu 12 ký tự bằng `SecureRandom`; `AppUser.mustChangePassword` được `JwtAuthFilter` kiểm tra mỗi request; `AuthService.changePassword` xóa cờ.

## Bổ sung phiên bản 2026-12-02 (đợt 2)

**Lược đồ (Flyway, chỉ thêm file mới; V1–V4 không sửa):**

| Migration | Nội dung |
|---|---|
| `V5__chuyen_di_va_nhat_ky.sql` | `hoa_don.ten_chu_ho` (bản chụp tên chủ hộ, backfill từ chủ hộ đang cư trú); `phan_anh.nguoi_gui_id` → NULL được, thêm `ten_nguoi_gui`, `so_can_gui` (backfill); bảng `chuyen_di`, `chuyen_di_cu_dan`, `nhat_ky_kiem_toan` |
| `V6__yeu_cau_xe.sql` | `dang_ky_xe.het_han`; bảng `yeu_cau_xe`, `yeu_cau_xe_tep` (LONGBLOB) |
| `V7__phan_anh_co_cau_truc.sql` | `phan_anh.vi_tri` (mặc định `KHAC`), `phan_anh.ngay_xay_ra` |

Đã kiểm tra: áp V5–V7 lên CSDL MySQL 8 đang có dữ liệu demo (Flyway “Successfully applied 3 migrations … now at version v7”; Hibernate `ddl-auto=validate` qua) và dựng mới từ V1 (có `DataSeeder`).

### Bảng mới

```mermaid
erDiagram
    can_ho ||--o{ chuyen_di : "lịch sử chuyển đi"
    chuyen_di ||--o{ chuyen_di_cu_dan : "cư dân của hộ"
    can_ho ||--o{ yeu_cau_xe : "gửi"
    dang_ky_xe |o--o{ yeu_cau_xe : "gia hạn/hủy"
    yeu_cau_xe ||--o| yeu_cau_xe_tep : "biểu mẫu"
    can_ho ||--o{ nhat_ky_kiem_toan : "ghi nhận"
    chuyen_di {
        bigint id PK
        bigint can_ho_id FK
        varchar so_can
        varchar ten_chu_ho
        date ngay_chuyen_di
        decimal no_con_lai
        varchar xac_nhan_no "KHONG_NO | BAO_LUU_NO"
        date han_luu_tru
        boolean da_an_danh
        varchar ly_do_an_danh "HET_THOI_HAN_LUU_TRU | YEU_CAU_NGHI_DINH_13"
    }
    yeu_cau_xe {
        bigint id PK
        bigint can_ho_id FK
        varchar loai_yeu_cau "DANG_KY_MOI | GIA_HAN | HUY"
        varchar trang_thai "CHO_DUYET | DA_DUYET | TU_CHOI | DA_HUY"
        bigint dang_ky_xe_id FK
        varchar bien_so
        varchar ly_do_tu_choi
    }
    yeu_cau_xe_tep {
        bigint id PK
        bigint yeu_cau_xe_id UK
        varchar ten_tep
        longblob noi_dung
    }
    nhat_ky_kiem_toan {
        bigint id PK
        datetime thoi_diem
        varchar hanh_dong
        varchar doi_tuong
        bigint can_ho_id
        varchar chi_tiet
    }
```

### Luồng chuyển đi (`MoveOutService.moveOut`, một `@Transactional`)

```mermaid
sequenceDiagram
    participant A as ADMIN (UI ngăn chi tiết)
    participant API as MoveOutAdminController
    participant S as MoveOutService
    participant DB as MySQL
    A->>API: GET /apartments/{id}/move-out-check
    API->>S: check()
    S-->>A: cư trú, xe, yêu cầu chờ, tài khoản, hóa đơn nợ
    A->>API: POST /apartments/{id}/move-out {ngayChuyenDi, baoLuuNo, ghiChuNo}
    API->>S: moveOut()
    alt còn nợ và chưa xác nhận bảo lưu + ghi chú
        S-->>A: 409 (không đổi gì)
    else hợp lệ
        S->>DB: chụp ten_chu_ho vào hóa đơn; tách người ghi nhận / người gửi khỏi tài khoản
        S->>DB: kết thúc cư trú + xe; yêu cầu xe chờ → TU_CHOI (Căn hộ đã chuyển đi)
        S->>DB: xóa tai_khoan; can_ho.trang_thai = TRONG
        S->>DB: ghi chuyen_di + nhat_ky_kiem_toan
        S-->>A: 201 ChuyenDiRes (hạn lưu trữ = +10 năm)
    end
```

Ẩn danh (`MoveOutService.anonymise`) là thao tác riêng, không hoàn tác; lý do hết hạn lưu trữ bị chặn (409) trước `han_luu_tru`.

### REST API bổ sung

| Phương thức | Đường dẫn | Quyền | Ghi chú |
|---|---|---|---|
| GET | `/api/admin/apartments/{id}/move-out-check` | ADMIN | danh sách kiểm tra |
| POST | `/api/admin/apartments/{id}/move-out` | ADMIN | `{ngayChuyenDi, baoLuuNo, ghiChuNo}` → 201 |
| GET | `/api/admin/move-outs?canHoId=` | ADMIN | lịch sử chuyển đi |
| POST | `/api/admin/move-outs/{id}/anonymise` | ADMIN | `{lyDo, ghiChu}` |
| GET | `/api/admin/audit-log?canHoId=&limit=` | ADMIN | nhật ký kiểm toán |
| GET | `/api/admin/vehicle-requests?trangThai&loai&canHoId` | ADMIN | hàng đợi duyệt |
| POST | `/api/admin/vehicle-requests/{id}/approve` · `/reject` `{lyDo}` | ADMIN | 409 nếu đã xử lý |
| GET | `/api/admin/vehicle-requests/{id}/file` | ADMIN | tải biểu mẫu |
| GET/POST | `/api/resident/vehicle-requests` | RESIDENT | POST `multipart/form-data`: `loaiYeuCau`, `dangKyXeId`, `bienSo`, `loaiXe`, `hangXe`, `mauXe`, `cuDanId`, `ghiChu`, tệp `tep` |
| POST | `/api/resident/vehicle-requests/{id}/cancel` | RESIDENT | rút lại yêu cầu đang chờ |
| GET | `/api/resident/vehicle-requests/{id}/file` | RESIDENT | tệp của căn mình |
| POST | `/api/resident/feedback` | RESIDENT | thêm `viTri`, `ngayXayRa`; 422 theo ô, 429 khi gửi quá nhanh |

### Kiểm tra phản ánh (`FeedbackValidator`)

Hàm tĩnh thuần (dễ kiểm thử bảng): trả danh sách `FieldIssue(field, code, message)`; `CommunicationService.submitFeedback` chạy theo thứ tự: validator → (tùy chọn) `FeedbackAiScreener` → giới hạn tần suất (429) → chống trùng 24 giờ (422) → lưu kèm bản chụp người gửi. Không bước nào ghi dữ liệu khi lỗi.

### Frontend

`api.js` nhận `FormData` và gắn `err.errors` (422); `ui.js` có `formModal` hỗ trợ ô `file`, lỗi theo ô (`showFieldErrors`/`clearFieldErrors`); `explorer.js` thêm mục “Chuyển đi / Trả căn”, “Lịch sử chuyển đi” và huy hiệu yêu cầu chờ; `vehicle-requests.js` là hàng đợi duyệt; `admin.js` chứa luồng chuyển đi/ẩn danh/duyệt; `resident.js` chứa trang Phương tiện mới và biểu mẫu phản ánh.


---

*Hết SDD. Kế hoạch và kết quả kiểm thử xem [03-Test-Plan-and-Report.md](03-Test-Plan-and-Report.md).*

## Bổ sung phiên bản 2026-12-02 (đợt 3 — hoàn thiện)

**Thông báo tự động khi duyệt/từ chối yêu cầu xe.** `VehicleRequestService.approve()` và `reject()` gọi `notifyResident(...)` trong **cùng giao dịch** với việc đổi trạng thái (không có thông báo mồ côi nếu duyệt thất bại). Thông báo là một dòng `thong_bao` loại `CHUNG` (ràng buộc CHECK của V1 chỉ cho `CHUNG/THU_PHI/KHAN_CAP/SU_KIEN`, nên **không thêm loại mới và không cần migration**), gắn `can_ho_id`; `ThongBaoRepository.findForCanHo` trả các thông báo chung (`can_ho_id` rỗng) và các thông báo của đúng căn. Nội dung gồm loại yêu cầu, biển số, giờ gửi, kết quả, lý do (nếu từ chối).

```mermaid
sequenceDiagram
    actor R as Cư dân
    actor A as Ban quản trị
    participant S as VehicleRequestService
    participant DB as MySQL
    R->>S: POST /api/resident/vehicle-requests
    A->>S: POST /api/admin/vehicle-requests/{id}/approve | reject {lyDo}
    S->>DB: cập nhật yeu_cau_xe (+ dang_ky_xe / het_han) + nhat_ky_kiem_toan
    S->>DB: INSERT thong_bao (CHUNG, can_ho_id)
    R->>S: GET /api/resident/notifications
    S-->>R: thông báo chung + thông báo của căn mình
```

**Giao diện (đợt 3).** `ui.js` có lõi phân trang phía trình duyệt: `table(..., {pageSize: 25})` và `pagedList(items, renderItem, {pageSize: 10})` hiển thị từng đợt với “Hiện thêm” / “Hiện tất cả” (một trình nghe `click` chung cho `[data-more]`), dùng cho bảng căn hộ, hóa đơn, danh sách thông báo và phản ánh. `explorer.js` ghi `#people?canHoId=<id>` bằng `history.replaceState` khi chọn căn và xóa khi đóng ngăn chi tiết. CSS thêm khối “P6”: lưới 2 cột `minmax(0,1fr)` không tràn, thanh phân đoạn cuộn ngang, quy tắc ≤ 560 px (kiểm tra ở 400 px: không có tràn ngang ở 21 màn hình quản trị/cư dân).


**Giao diện (đợt 4 — màn hình Căn hộ và Hóa đơn).** `explorer.js` có thêm chế độ `apartments`: chip tầng + lưới thẻ căn (số căn, diện tích, loại, trạng thái, ghi chú, chip công nợ), bộ lọc loại căn, nút “Thêm căn hộ” và ngăn chi tiết có biểu mẫu sửa tại chỗ (lỗi hiển thị dưới từng ô), tóm tắt cư dân/phương tiện/công nợ và mục “Xóa căn hộ”; `admin.js` thêm dải KPI (tổng / đang ở / cho thuê / trống). `invoice-board.js` (mới) dựng màn Hóa đơn: chọn đợt thu, bốn thẻ KPI (phải thu, đã thu, tỉ lệ, số căn còn nợ), thanh phân đoạn trạng thái kèm số đếm, danh sách có thanh tiến độ thu, “Bản đồ nợ” theo tầng, ngăn chi tiết (khoản thu theo nhóm có tổng phụ, lịch sử thanh toán, “Ghi nhận thanh toán” gọi `POST /api/admin/payments`) và nút xuất Excel. Đường dẫn cũ `#invoices?trangThai=CON_NO` vẫn dùng được (xem tất cả đợt, chỉ hóa đơn còn nợ). Trang Thông báo của BQL thêm huy hiệu “Căn X” cho thông báo gửi riêng. Về API, `GlobalExceptionHandler.handleValidation` giữ mã 400 và trường `message` cũ, đồng thời thêm mảng `errors` `[{field, code, message}]` với thông điệp tiếng Việt (“Giá trị tối đa là 30”, “Tối đa 255 ký tự”…) để biểu mẫu hiển thị lỗi theo ô. Cơ sở và nguồn tham khảo: [05-UX-Research.md](05-UX-Research.md) mục 4.