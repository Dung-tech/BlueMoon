# Kế hoạch và Báo cáo kiểm thử BlueMoon

**Phiên bản:** 1.0 — 30/11/2026 (Asia/Bangkok)  
**Đối tượng:** đồ án IT4082 (bài 9.1–9.3: đăng nhập, khoản thu, thu phí — hộp trắng / bảng quyết định / hộp đen)  
**Mã nguồn test:** `Backend/src/test/java/com/bluemoon/`  
**Minh chứng tự động:** Surefire XML trong `Backend/target/surefire-reports/` (kết quả ghi ngày 30/11/2026 trước khi nâng runtime dùng `maven:3.9-eclipse-temurin-17`; kiểm chứng sau nâng cấp chạy trên Java 25 LTS).  
**Minh chứng thủ công:** Smoke Test trên Docker Desktop máy **HH315**, cùng ngày 30/11/2026

---

## 1. Kế hoạch kiểm thử

### 1.1 Mục tiêu

- Chứng minh các yêu cầu SRS (đăng nhập, RBAC, quy tắc 30 tầng, lập hóa đơn, thanh toán, chỉ số tiện ích, xuất Excel, cổng cư dân) hoạt động đúng.
- Làm cơ sở chấm điểm phần đảm bảo chất lượng (Chương 9) và cổng CI (`mvn -B test`).
- Không thay thế kiểm thử chấp nhận với giảng viên; Smoke Test trên Docker là kiểm thử hệ thống với stack thật (MySQL 8 + Nginx + Spring Boot).

### 1.2 Phạm vi

**Trong phạm vi**

- 6 lớp JUnit 5: đơn vị (trạng thái hóa đơn, JWT, bảng quyết định tầng) và tích hợp (Spring Boot + H2 chế độ MySQL + dữ liệu `DataSeeder` + MockMvc).
- Smoke Test HTTP/UI trên Docker Compose đã `healthy`.
- Ánh xạ yêu cầu → test (mục 4).

**Ngoài phạm vi**

- Kiểm thử tải / bảo mật xâm nhập (penetration).
- Kiểm thử trình duyệt tự động (Playwright/Cypress) — chưa có trong repo.
- Kiểm thử sao lưu/phục hồi volume (chỉ mô tả vận hành trong SRS NFR-06).

### 1.3 Chiến lược

| Lớp | Kỹ thuật | Môi trường |
|---|---|---|
| Đơn vị | Hộp trắng (`HoaDon.capNhatTrangThai`, `JwtService`) và bảng quyết định 30 tầng | JVM, không I/O CSDL |
| Tích hợp service | Hộp đen + hộp trắng trên `BillingService`, `PeopleService`, `AuthService`, `ApartmentService` | `@SpringBootTest` + `@Transactional` (rollback) + H2 |
| Tích hợp API / bảo mật | Hộp đen qua MockMvc | Cùng context, seed bật |
| Hệ thống | Smoke Test thủ công/script HTTP trên stack Docker thật | MySQL 8 + backend + frontend |

### 1.4 Môi trường

**Kiểm thử tự động (JUnit)** — `Backend/src/test/resources/application.properties`:

- H2 in-memory, `MODE=MySQL`, `DATABASE_TO_LOWER=TRUE`.
- `spring.jpa.hibernate.ddl-auto=create-drop`, **Flyway tắt** (lược đồ do Hibernate tạo theo entity để test nhanh).
- `app.seed.enabled=true` — cùng `DataSeeder` với môi trường thật.
- `app.jwt.secret` chỉ dùng trong test (chuỗi ≥ 32 byte, không phải secret triển khai).

Chạy:

```bash
cd Backend && mvn test
# hoặc
docker run --rm -v "${PWD}/Backend:/app" -w /app maven:3.9-eclipse-temurin-25 mvn -B test
```

**Kiểm thử hệ thống (Smoke)** — Docker Compose + `.env` trên HH315:

| Container | Image / build | Cổng host | Health |
|---|---|---|---|
| `bluemoon-mysql` | `mysql:8.0` | 3307 | `mysqladmin ping` |
| `bluemoon-backend` | Dockerfile Backend (Temurin 25 LTS JRE) | 8080 | `curl /actuator/health` |
| `bluemoon-frontend` | Dockerfile FrontEnd (`nginx:1.27-alpine`) | 3000 | `wget login.html` |

Flyway chạy `V1__init.sql`, sau đó Hibernate `validate`. Dữ liệu mẫu nạp một lần khi CSDL trống.

### 1.5 Tiêu chí đạt / không đạt

| Cổng | Đạt khi | Không đạt khi |
|---|---|---|
| Tự động | `Tests run: 88, Failures: 0, Errors: 0, Skipped: 0` và `BUILD SUCCESS` | Bất kỳ test đỏ, lỗi biên dịch, hoặc số test khác 88 mà chưa cập nhật tài liệu |
| CI | Cả hai job `backend-test` và `docker-validate` xanh | `mvn -B test` thất bại hoặc `docker compose --env-file .env.example config` không exit 0 |
| Smoke | Các bước mục 3 đều đúng mã HTTP và chữ ký file; 3 container `healthy` | Health không `UP`, RBAC sai, Excel không phải OOXML, UI không trả 200 |
| Hồi quy thanh toán | Nộp một phần → `NOP_MOT_PHAN`, nộp nốt → `DA_NOP`, còn nợ 0; nộp vượt / trùng mã GD bị từ chối | Sai trạng thái hoặc cho phép nộp vượt |

---

## 2. Kết quả kiểm thử tự động — 11 lớp JUnit 5

**Tổng hợp Surefire (2026-12-02, `mvnw clean test`, Java 25):** `Tests run: 88, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS` (46 test cũ + 42 test mới của đợt 2: chuyển đi, yêu cầu xe, kiểm tra phản ánh).

| Lớp test | Số test | Kết quả | Thời gian Surefire (xấp xỉ) | Loại |
|---|---:|---|---|---|
| `com.bluemoon.AccountFundRulesApiTest` | 9 | PASS | — | Tích hợp API / MockMvc (có rollback) |
| `com.bluemoon.ApartmentRulesTest` | 7 | PASS | 0,047 s | Đơn vị, bảng quyết định |
| `com.bluemoon.AuthAndPeopleServiceTest` | 5 | PASS | 1,971 s | Tích hợp service |
| `com.bluemoon.BillingServiceTest` | 7 | PASS | 0,168 s | Tích hợp service |
| `com.bluemoon.FeedbackApiTest` | 6 | PASS | — | Tích hợp API / MockMvc (có rollback) |
| `com.bluemoon.FeedbackValidatorTest` | 24 | PASS | — | Đơn vị, bảng quyết định (tham số hóa) |
| `com.bluemoon.HoaDonStatusTest` | 3 | PASS | 0,002 s | Đơn vị |
| `com.bluemoon.JwtServiceTest` | 4 | PASS | 0,008 s | Đơn vị |
| `com.bluemoon.MoveOutApiTest` | 5 | PASS | — | Tích hợp API / MockMvc (có rollback) |
| `com.bluemoon.SecurityApiTest` | 11 | PASS | 9,630 s | Tích hợp API / MockMvc |
| `com.bluemoon.VehicleRequestApiTest` | 7 | PASS | — | Tích hợp API / MockMvc (có rollback) |
| **Tổng** | **88** | **88/88 PASS** | | |

### 2.0 `AccountFundRulesApiTest` (9) — bản sửa đổi 2026-12-02

| Test | Kiểm tra | Kết quả |
|---|---|---|
| `everySeededApartmentCodeFollowsTheScheme` | Cả 214 `so_can` khớp quy ước `K0[1-8]` / `DV[2-5]0[1-3]` / tầng 6–29 + `0[1-8]` / `PH300[12]` | PASS |
| `oneAccountPerApartmentWithGeneratedPasswordAndApartmentBecomesOccupied` | Cấp tài khoản cho căn 601 (có chủ hộ): tên đăng nhập `601`, mật khẩu tạm 12 ký tự, có `chuHo` + `cccdChuHo`, `mustChangePassword`, căn chuyển `DANG_O`; cấp lần hai và cấp cho căn 1205 đã có tài khoản bị 409 | PASS |
| `apartmentWithoutHeadOfHouseholdCannotGetAnAccount` | Căn 602 chưa có chủ hộ → 409 | PASS |
| `accountListShowsApartmentHeadAndCccdAndOnlyAdminCanGrant` | Danh sách tài khoản có căn hộ, chủ hộ, CCCD; cư dân gọi cấp tài khoản → 403 | PASS |
| `firstLoginForcesPasswordChangeBeforeAnyOtherApi` | Đăng nhập bằng mật khẩu tạm → mọi API trừ `/me` và `change-password` trả 403 `PASSWORD_CHANGE_REQUIRED`; đổi mật khẩu xong dùng được API, lần đăng nhập sau `mustChangePassword=false` | PASS |
| `resetPasswordIssuesNewTemporaryPasswordAndForcesChangeAgain` | Cấp lại mật khẩu tạm cho căn 603 → lại bắt đổi mật khẩu | PASS |
| `fundAllowsRepeatedContributionsWithMinimumAndSimulatedTransaction` | Số tiền < 10.000, 0, âm, số lẻ, `TIEN_MAT` → 400 (không lưu); 10.000 QR và 25.000 chuyển khoản → 201, mã `SIM-…`, tổng cộng dồn, lịch sử đủ | PASS |
| `onlyAdminCreatesFundsAndFundsAreNeverBulkBilled` | Cư dân tạo đợt thu → 403; lập hóa đơn hàng loạt cho quỹ → 400; số hóa đơn quỹ chỉ bằng số hộ đã đóng | PASS |
| `rulesAreAdminEditedAndResidentReadOnly` | Nội quy: cư dân đọc được, thêm/xóa → 403, chưa đăng nhập → 401; admin thêm/sửa/ẩn/xóa; mục bị ẩn không hiện với cư dân | PASS |

### 2.1 `ApartmentRulesTest` (7) — bảng quyết định 30 tầng

Phương thức duy nhất `expectedTypeByFloor` là `@ParameterizedTest` với `@CsvSource`:

| # | Tầng | Loại kỳ vọng | Kết quả |
|---|---:|---|---|
| 1 | 1 | `KIOT` | PASS |
| 2 | 2 | `DICH_VU` | PASS |
| 3 | 5 | `DICH_VU` | PASS |
| 4 | 6 | `CAN_HO` | PASS |
| 5 | 17 | `CAN_HO` | PASS |
| 6 | 29 | `CAN_HO` | PASS |
| 7 | 30 | `PENTHOUSE` | PASS |

Khớp `ApartmentService.expectedType`: tầng 1 → ki-ốt; ≤ 5 → dịch vụ; ≤ 29 → căn hộ; còn lại → penthouse.

### 2.2 `HoaDonStatusTest` (3) — hộp trắng trạng thái hóa đơn

| Test | Đầu vào (`tongTien`, `daThanhToan`) | Kỳ vọng | Kết quả |
|---|---|---|---|
| `unpaid` | 1.000.000 / 0 | `CHUA_NOP`, còn nợ 1.000.000 | PASS |
| `partial` | 1.000.000 / 400.000 | `NOP_MOT_PHAN`, còn nợ 600.000 | PASS |
| `paid` | 1.000.000 / 1.000.000 | `DA_NOP`, còn nợ 0 | PASS |

### 2.3 `JwtServiceTest` (4)

| Test | Nội dung | Kết quả |
|---|---|---|
| `generateAndValidate` | Sinh token rồi đọc lại username `admin` | PASS |
| `tamperedTokenIsRejected` | Token bị sửa và chuỗi không phải JWT → empty | PASS |
| `tokenFromOtherSecretIsRejected` | Token ký bằng secret khác → empty | PASS |
| `shortSecretFailsFast` | Secret `"short"` ném `IllegalStateException` | PASS |

### 2.4 `AuthAndPeopleServiceTest` (5)

| Test | Nội dung (hộp đen / xám trên service) | Kết quả |
|---|---|---|
| `changePasswordRequiresCurrentPassword` | Sai mật khẩu cũ thì bị từ chối; đổi `Cudan@123` → `NewPass@123` rồi đăng nhập `603` thành công (rollback nên không ảnh hưởng dữ liệu thật) | PASS |
| `apartmentTypeMustMatchFloor` | Tầng 10 + `PENTHOUSE` bị từ chối (thông báo chứa `CAN_HO`); tầng 10 + `CAN_HO` tạo được | PASS |
| `duplicateApartmentNumberIsRejected` | Trùng số căn `1205` bị từ chối | PASS |
| `onlyOneActiveHeadPerApartmentAndTamTruWorks` | Thêm chủ hộ thứ hai cho căn 1205 bị 409 “chủ hộ”; thêm tạm trú rồi kết thúc được | PASS |
| `duplicateCccdIsRejected` | Hai cư dân cùng CCCD `012345678901` bị từ chối | PASS |

### 2.5 `BillingServiceTest` (7) — khoản thu và thu phí

| Test | Nội dung | Kết quả |
|---|---|---|
| `partialThenFullPaymentUpdatesStatus` | Nộp một nửa → `NOP_MOT_PHAN`; nộp nốt (chuyển khoản, mã `GD-TEST-001`) → `DA_NOP`, còn nợ 0 | PASS |
| `overpaymentIsRejected` | Nộp `tongTien + 1` bị từ chối, thông báo chứa “vượt quá” | PASS |
| `duplicateTransactionCodeIsRejected` | Trùng mã `GD-DUP` bị từ chối | PASS |
| `generateInvoicesForNewPeriodIsIdempotentAndUsesBriefPrices` | Đợt `T12-2026`: số hóa đơn tạo = số căn không trống; lần 2 tạo 0, bỏ qua đúng số đó. Căn 1205: `62×5000 + 62×7000 + 2×70000 + 1.200.000`, trạng thái `CHUA_NOP` | PASS |
| `closedPeriodCannotGenerate` | Đợt `DONG` không lập được hóa đơn | PASS |
| `voluntaryFeeCannotBeMandatory` | `DONG_GOP` + `batBuoc=true` bị từ chối | PASS |
| `utilityReadingAmountIsComputedFromUnitPrice` | Điện 100 → 300 (200 kWh) thành tiền `200×3500`; chỉ số nước mới < cũ bị từ chối | PASS |

### 2.6 `SecurityApiTest` (11) — API và phân quyền

| Test | Nội dung | Kết quả |
|---|---|---|
| `healthIsPublic` | `GET /api/health` → 200, `status=UP` | PASS |
| `loginWithWrongPasswordReturns401` | `admin` + mật khẩu sai → 401 | PASS |
| `loginWithBlankFieldsReturns400` | `username` rỗng → 400 | PASS |
| `adminEndpointWithoutTokenReturns401Json` | `GET /api/admin/apartments` không token → 401 JSON | PASS |
| `invalidTokenReturns401` | `Authorization: Bearer abc.def.ghi` → 401 | PASS |
| `adminCanReadSeededData` | Login `admin`/`Admin@123`; `/me` role `ADMIN`; 214 căn; tầng 30 toàn `PENTHOUSE`; overview `tongCanHo=214`, có `theoDotThu`; `GUI_XE_MAY=70000`, `GUI_O_TO=1200000` | PASS |
| `residentIsForbiddenFromAdminButSeesOwnData` | cư dân `1205` gọi `/api/admin/apartments` → 403; `/api/resident/invoices` mọi `soCan=1205`; căn 1205; đúng 3 xe; có thông báo | PASS |
| `residentCannotReadOtherApartmentInvoice` | cư dân `1205` gọi hóa đơn căn khác → 403 | PASS |
| `residentCanSubmitFeedback` | cư dân `603` gửi phản ánh `KY_THUAT` → 201, `trangThai=MOI` | PASS |
| `excelExportReturnsXlsx` | `/api/admin/export/invoices` 200, Content-Type OOXML, độ dài > 1000, 2 byte đầu `PK`; export payments 200 | PASS |
| `swaggerDocsArePublic` | `GET /v3/api-docs` → 200 | PASS |

---

### 2.7 Đợt 2 (2026-12-02): chuyển đi, yêu cầu xe, kiểm tra phản ánh

`ApiTestBase` (lớp cha, `@SpringBootTest` + `@Transactional` mỗi test rollback) cung cấp đăng nhập, gọi API và `sync()` (flush + clear sau cập nhật hàng loạt).

| Lớp / test | Kiểm tra |
|---|---|
| `MoveOutApiTest.checklistShowsDebtAndMoveOutIsBlockedUntilConfirmed` | checklist liệt kê nợ; chuyển đi bị 409 khi thiếu xác nhận bảo lưu hoặc ghi chú; thành công thì cư trú/xe kết thúc, tài khoản bị xóa (JWT cũ 401), căn về `TRONG`, hóa đơn còn nguyên + `tenChuHo`, phản ánh còn nguyên; cấp lại chủ hộ + tài khoản mới cho căn đó được |
| `…moveOutWithoutDebtNeedsNoConfirmationAndRejectsPendingVehicleRequests` | căn không nợ chuyển đi không cần xác nhận; yêu cầu xe chờ bị từ chối (`TU_CHOI`, “Căn hộ đã chuyển đi”) |
| `…emptyApartmentCannotMoveOutAndResidentsAreForbidden` | căn trống 409; cư dân gọi API chuyển đi 403 |
| `…decree13RequestAnonymisesPersonalDataButKeepsVoucherNames` | ẩn danh theo NĐ 13: CCCD/SĐT bị xóa, tên chủ hộ trên hóa đơn giữ nguyên; thiếu ghi chú 400; ẩn danh trước hạn bằng lý do hết hạn 409; tên người gửi phản ánh thành “Cư dân đã ẩn danh”; ẩn danh lần hai 409 |
| `…anonymiseAfterRetentionExpiryAlsoScrubsVoucherNames` | lý do hết hạn lưu trữ bị chặn trước hạn (409); sau hạn thì ẩn cả tên trên chứng từ |
| `VehicleRequestApiTest.newRequestChangesNothingUntilApprovedAndBillingFollowsApprovedVehiclesOnly` | yêu cầu chờ không đổi số xe và không đổi tiền hóa đơn; sau duyệt mới tính phí (so hai đợt thu); duyệt lần hai 409 |
| `…renewalRequiresAFormFileAndSetsExpiryWhenApproved` | thiếu tệp → 422 `tep/REQUIRED`; `.exe` và PDF giả (nội dung PNG) → `INVALID_FILE`, không lưu; hợp lệ → lưu; trùng yêu cầu chờ → 422; duyệt → `het_han` |
| `…cancellationEndsTheVehicleOnlyAfterApproval` | yêu cầu hủy chỉ kết thúc xe sau khi duyệt |
| `…rejectNeedsAReasonAndResidentsCannotDecide` | từ chối thiếu lý do 422; cư dân gọi duyệt/từ chối 403; cư dân thấy lý do |
| `…residentsOnlyTouchTheirOwnVehiclesAndCanWithdrawPendingRequests` | không đụng xe/yêu cầu/tệp của căn khác; rút lại yêu cầu chờ |
| `…newRequestFormReportsEveryProblemField` | lỗi theo từng ô (biển số, loại xe, chủ xe…) |
| `…bqlCanStillAddAndDeleteVehiclesDirectly` | BQL thêm/hủy xe trực tiếp, phí cập nhật |
| `FeedbackApiTest` (6) | form rỗng → 422 đủ 4 trường, không lưu; nội dung rác → 422 theo ô; hợp lệ lưu kèm vị trí và admin thấy; trùng 24 giờ; gửi đủ số phản ánh cho phép trong 10 phút thì phản ánh kế tiếp → 429 và không lưu; chưa đăng nhập 401 và không có bean `FeedbackAiScreener` mặc định |
| `FeedbackValidatorTest` (24 hàng) | bảng quyết định: rỗng, quá ngắn/dài, lặp ký tự, lặp từ, ít chữ cái, link spam, ngày tương lai/quá cũ/sai định dạng, danh mục/vị trí không hợp lệ, trường hợp hợp lệ |

**Chạy thực trên Docker (2026-12-02, Windows HH315, Chrome headless):** Flyway áp V5–V7 lên CSDL MySQL 8 đang có dữ liệu demo thành công (`now at version v7`), backfill đúng (58/73 hóa đơn có `ten_chu_ho` — các hóa đơn còn lại thuộc căn chưa có chủ hộ; 3/3 phản ánh có `ten_nguoi_gui`); dựng mới từ V1 với seed (yêu cầu xe mẫu căn 1205 và 603) và đi hết luồng giao diện: cư dân gửi gia hạn kèm tệp (`.exe` bị từ chối, PDF được nhận), đăng ký xe sai/đúng, phản ánh rỗng/rác/hợp lệ; BQL duyệt, từ chối (lý do quá ngắn bị 422), chuyển đi căn 1205 có nợ (chặn khi chưa xác nhận → bảo lưu → thành công), ẩn danh theo NĐ 13 (CCCD/SĐT = NULL, hóa đơn giữ tên chủ hộ, 4 dòng nhật ký kiểm toán), rate limit 429 sau 5 phản ánh, cư dân gọi API admin 403. Danh sách vấn đề của trình duyệt chỉ gồm các phản hồi 422 chủ ý khi thử lỗi; không có lỗi JavaScript. Ảnh chụp: `bluemoon-ux/p3-*.png`.

## 3. Báo cáo Smoke Test trên Docker Desktop (HH315)

Môi trường: máy **HH315**, Docker Desktop, nhánh `feat/rebuild-clean`. Lúc kiểm tra lại (cùng ngày), `docker compose ps` cho thấy cả 3 container **Up (healthy)**.

Hai mốc thời gian (Asia/Bangkok, UTC+7):

- **19:09** — bước thu tiền thử (ghi 2 giao dịch thật vào hóa đơn mẫu `HD-DG-NGHEO-2026-1007`).
- **19:31** — kiểm tra lại **chỉ đọc**: health, đăng nhập, thống kê, RBAC, Excel, trang frontend. Không ghi thanh toán mới.

### 3.1 Bảng kết quả

| # | Bước | Cách kiểm | Kết quả đo được | Đạt? |
|---|---|---|---|---|
| ST-01 | Health backend | `GET http://localhost:8080/actuator/health` | HTTP **200**, body `{"status":"UP"}` | Đạt |
| ST-02 | Health API nghiệp vụ | `GET http://localhost:8080/api/health` | HTTP **200**, `status=UP`, `service=bluemoon-backend`, `time` UTC | Đạt |
| ST-03 | Đăng nhập admin | `POST /api/auth/login` `{admin, Admin@123}` | HTTP **200**, có JWT | Đạt |
| ST-04 | Thống kê tổng quan | `GET /api/admin/stats/overview` (Bearer admin) | HTTP **200**. Số liệu lúc 19:31: xem bảng 3.2 | Đạt |
| ST-05 | Danh sách căn hộ | `GET /api/admin/apartments` | HTTP **200**, **214** phần tử | Đạt |
| ST-06 | Chưa đăng nhập | `GET /api/admin/apartments` không header | HTTP **401** | Đạt |
| ST-07 | RBAC cư dân | Login `1205` / `Cudan@123`, gọi `/api/admin/apartments` | HTTP **403** | Đạt |
| ST-08 | Cổng cư dân | `GET /api/resident/invoices` với token cư dân `1205` | HTTP **200**, **3** hóa đơn (đúng các đợt seed của căn 1205) | Đạt |
| ST-09 | Xuất Excel hóa đơn | `GET /api/admin/export/invoices` | HTTP **200**, Content-Type OOXML, `Content-Disposition: attachment; filename="hoa-don.xlsx"`, 2 byte đầu **`PK`**, kích thước **7399** byte | Đạt |
| ST-10 | Xuất Excel thanh toán | `GET /api/admin/export/payments` | HTTP **200**, cùng Content-Type, filename `thanh-toan.xlsx`, chữ ký **`PK`**, kích thước **6223** byte | Đạt |
| ST-11 | Thanh toán 2 đợt | `POST /api/admin/payments` trên `HD-DG-NGHEO-2026-1007` (căn 1007, quỹ vì người nghèo, tổng 100.000 đ) | 19:09: nộp **50.000** `TIEN_MAT` (người nộp “Smoke test”) → hóa đơn chuyển `NOP_MOT_PHAN`; ngay sau đó nộp **50.000** `CHUYEN_KHOAN` mã `SMOKE-76` → **`DA_NOP`**, còn nợ 0. 19:31 đọc lại: `daThanhToan=100000`, `conNo=0`, `trangThai=DA_NOP` (thanh toán id 47 và 48) | Đạt |
| ST-12 | Frontend UI | `GET http://localhost:3000/login.html`, `/admin.html`, `/resident.html`, `/js/admin.js`, `/js/resident.js`, `/css/style.css` | Tất cả HTTP **200**. `login.html` 1651 byte. Trước đó, khi `docker compose up --build` xong, đã mở thử 7 màn hình ADMIN và 4 màn hình Cư dân — giao diện chạy, không lỗi JavaScript trên console | Đạt |

### 3.2 Số liệu `GET /api/admin/stats/overview` lúc 19:31 (Asia/Bangkok)

Các số này là **trạng thái CSDL sau bước ST-11**, không phải số “sạch vừa seed”. Muốn số liệu seed tinh khiết: `docker compose down -v && docker compose up -d`.

| Trường | Giá trị |
|---|---:|
| `tongCanHo` | 214 |
| `canHoDangO` | 21 |
| `canHoChoThue` | 11 |
| `canHoTrong` | 182 |
| `tongCuDan` | 75 |
| `tamTru` | 14 |
| `tamVang` | 1 |
| `xeMay` | 38 |
| `oTo` | 9 |
| `tongHoaDon` | 96 |
| `hoaDonChuaNop` | 49 |
| `hoaDonNopMotPhan` | 8 |
| `hoaDonDaNop` | 39 |
| `tongPhaiThu` | 162.824.000 |
| `tongDaThu` | 90.979.500 |
| `tongConNo` | 71.844.500 |
| `tyLeThu` | 55,88 % |
| `phanAnhMoi` | 1 |
| `phanAnhDangXuLy` | 1 |

Xe đang hiệu lực: 38 + 9 = **47**. Hóa đơn: 3 đợt × 32 căn đang dùng = **96**.

Theo đợt (cùng lần gọi API):

| `maDot` | Số HĐ | Phải thu | Đã thu | Số hộ `DA_NOP` |
|---|---:|---:|---:|---:|
| `DG-NGHEO-2026` | 32 | 3.200.000 | 900.000 | 9 |
| `T11-2026` | 32 | 77.480.500 | 20.628.250 | 5 |
| `T10-2026` | 32 | 82.143.500 | 69.451.250 | 25 |

(`DG-NGHEO-2026` đã thu 900.000 gồm các khoản seed sẵn cộng 100.000 đ vừa nộp ở ST-11.)

---

## 4. Ma trận phủ yêu cầu → test case

| Yêu cầu SRS | Test tự động | Smoke Test HH315 |
|---|---|---|
| FR-V1-01 Đăng nhập | `loginWithWrongPasswordReturns401`, `loginWithBlankFieldsReturns400` | ST-03 |
| FR-V1-02 Đổi mật khẩu | `changePasswordRequiresCurrentPassword` | — (có nút trên UI, không lặp lại trên CSDL thật) |
| FR-V1-03 Căn hộ / 30 tầng | `ApartmentRulesTest` (7), `apartmentTypeMustMatchFloor`, `duplicateApartmentNumberIsRejected`, `adminCanReadSeededData` | ST-05 (214 căn) |
| FR-V1-04 CCCD duy nhất | `duplicateCccdIsRejected` | — |
| FR-V1-05 Chủ hộ / tạm trú | `onlyOneActiveHeadPerApartmentAndTamTruWorks` | Overview `tamTru=14`, `tamVang=1` |
| FR-V1-07 Khoản thu | `voluntaryFeeCannotBeMandatory`, đơn giá xe trong `adminCanReadSeededData` | — |
| FR-V1-08 / FR-V1-09 Lập hóa đơn | `generateInvoicesForNewPeriodIsIdempotentAndUsesBriefPrices`, `closedPeriodCannotGenerate` | 96 hóa đơn trên overview |
| FR-V1-11 Thanh toán | `HoaDonStatusTest` (3), `partialThenFullPaymentUpdatesStatus`, `overpaymentIsRejected`, `duplicateTransactionCodeIsRejected` | ST-11 (2 đợt nộp) |
| FR-V1-12 Thống kê | `adminCanReadSeededData` (`tongCanHo`, `theoDotThu`) | ST-04 |
| FR-V1-13 Excel | `excelExportReturnsXlsx` | ST-09, ST-10 |
| FR-V1-16..18 Cổng cư dân | `residentIsForbiddenFromAdminButSeesOwnData`, `residentCannotReadOtherApartmentInvoice`, `residentCanSubmitFeedback` | ST-07, ST-08 |
| FR-V2-01..04 Xe & chỉ số | `utilityReadingAmountIsComputedFromUnitPrice`; 3 xe căn 1205; generate invoice gồm phí xe | Overview 47 xe |
| FR-OPS-01..02 Health / Swagger | `healthIsPublic`, `swaggerDocsArePublic` | ST-01, ST-02 |
| NFR-01..02 JWT / RBAC | `JwtServiceTest` (4), `adminEndpointWithoutTokenReturns401Json`, `invalidTokenReturns401`, test 403 cư dân | ST-06, ST-07 |
| NFR-05 Docker | — (CI `docker-validate`) | 3 container healthy; ST-12 frontend 200 |
| FR-V4-01..06 Chuyển đi / ẩn danh / nhật ký | `MoveOutApiTest` (5) | Docker 02/12: chuyển đi căn 1205 + ẩn danh NĐ 13 (ảnh `p3-moveout-*`, `p3-anonymise-*`) |
| FR-V5-01..05 Yêu cầu xe | `VehicleRequestApiTest` (7) | Docker 02/12: hàng đợi duyệt, gia hạn kèm tệp (ảnh `p3-admin-vehicle-queue`, `p3-resident-renew-*`) |
| FR-V6-01..05 Kiểm tra phản ánh | `FeedbackValidatorTest` (24), `FeedbackApiTest` (6) | Docker 02/12: lỗi theo ô, 429 (ảnh `p3-resident-feedback-*`) |

**Độ phủ:** mọi yêu cầu chức năng V1/V2 trong SRS đều có ít nhất một test tự động hoặc một bước Smoke (thường là cả hai). FR-V1-06 (cấp tài khoản) được phủ trực tiếp bởi `AccountFundRulesApiTest` (từ bản 2026-12-02) và qua đăng nhập `1205`/`603`. FR-V1-14 (gửi thông báo) được phủ khi cư dân đọc được thông báo seed. NFR-06 (sao lưu) là quy ước vận hành, không có test tự động.

---

> **Ghi chú:** các con số ở mục Smoke Test (96 hóa đơn, 3 hóa đơn cho căn 1205, …) là của bản 30/11/2026 trước khi quỹ vì người nghèo thôi lập hóa đơn hàng loạt; cần chạy lại Smoke Test khi chốt báo cáo cuối. Kiểm tra bản sửa đổi 2026-12-02 trên Docker + Chrome headless (ảnh trong thư mục chụp màn hình riêng) đã chạy Flyway V2–V4 trên dữ liệu cũ thành công.

## 5. Kết luận

Hệ thống **đạt** tiêu chí kế hoạch tại thời điểm 30/11/2026: **46/46** test JUnit 5 PASS (nay là **88/88** sau đợt 2, xem mục 2.7) và toàn bộ bước Smoke Test trên Docker Desktop HH315 PASS. Hai giao dịch thử `SMOKE-76` / tiền mặt trên hóa đơn `HD-DG-NGHEO-2026-1007` vẫn còn trong volume MySQL cho đến khi nhóm reset dữ liệu.

Cổng chất lượng thường trực: job GitHub Actions `backend-test` chạy `mvn -B test` trên mọi push `main` / `feat/**` và mọi pull request vào `main` (xem [04-Team-Workflow-and-Demo.md](04-Team-Workflow-and-Demo.md) và [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)).
