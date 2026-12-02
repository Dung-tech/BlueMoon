# Kế hoạch và Báo cáo kiểm thử BlueMoon

**Phiên bản:** 1.0 — 30/11/2026, cập nhật 02/12/2026 (Asia/Bangkok): 92 test, Smoke Test dựng mới đợt 3  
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
| Tự động | `Tests run: 92, Failures: 0, Errors: 0, Skipped: 0` và `BUILD SUCCESS` | Bất kỳ test đỏ, lỗi biên dịch, hoặc số test khác 92 mà chưa cập nhật tài liệu |
| CI | Cả hai job `backend-test` và `docker-validate` xanh | `mvn -B test` thất bại hoặc `docker compose --env-file .env.example config` không exit 0 |
| Smoke | Các bước mục 3 đều đúng mã HTTP và chữ ký file; 3 container `healthy` | Health không `UP`, RBAC sai, Excel không phải OOXML, UI không trả 200 |
| Hồi quy thanh toán | Nộp một phần → `NOP_MOT_PHAN`, nộp nốt → `DA_NOP`, còn nợ 0; nộp vượt / trùng mã GD bị từ chối | Sai trạng thái hoặc cho phép nộp vượt |

---

## 2. Kết quả kiểm thử tự động — 13 lớp JUnit 5

**Tổng hợp Surefire (2026-12-02, `mvnw clean test`, Java 25):** `Tests run: 92, Failures: 0, Errors: 0, Skipped: 0 — BUILD SUCCESS` (46 test cũ + 42 test của đợt 2: chuyển đi, yêu cầu xe, kiểm tra phản ánh + 2 test thông báo tự động của đợt 3 + 2 test lỗi kiểm tra theo trường của đợt 4).

| Lớp test | Số test | Kết quả | Thời gian Surefire (xấp xỉ) | Loại |
|---|---:|---|---|---|
| `com.bluemoon.AccountFundRulesApiTest` | 9 | PASS | — | Tích hợp API / MockMvc (có rollback) |
| `com.bluemoon.ApartmentValidationErrorsTest` | 2 | PASS | — | Tích hợp API / MockMvc (có rollback) |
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
| `com.bluemoon.VehicleRequestNotificationTest` | 2 | PASS | 0,940 s | Tích hợp API / MockMvc (có rollback) |
| **Tổng** | **92** | **92/92 PASS** | | |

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
| `VehicleRequestNotificationTest` (2) | gửi yêu cầu → chưa có thông báo; duyệt → căn gửi nhận thông báo “đã được duyệt” (nêu biển số); từ chối → thông báo “bị từ chối” nêu đúng lý do và `soCan=1205`; căn 603 không thấy thông báo của căn 1205. Chuyển đi căn 1205 khi còn yêu cầu chờ → không tạo thông báo (tài khoản đã gỡ), số thông báo trên API admin không đổi |
| `FeedbackApiTest` (6) | form rỗng → 422 đủ 4 trường, không lưu; nội dung rác → 422 theo ô; hợp lệ lưu kèm vị trí và admin thấy; trùng 24 giờ; gửi đủ số phản ánh cho phép trong 10 phút thì phản ánh kế tiếp → 429 và không lưu; chưa đăng nhập 401 và không có bean `FeedbackAiScreener` mặc định |
| `FeedbackValidatorTest` (24 hàng) | bảng quyết định: rỗng, quá ngắn/dài, lặp ký tự, lặp từ, ít chữ cái, link spam, ngày tương lai/quá cũ/sai định dạng, danh mục/vị trí không hợp lệ, trường hợp hợp lệ |

**Chạy thực trên Docker (2026-12-02, Windows HH315, Chrome headless):** Flyway áp V5–V7 lên CSDL MySQL 8 đang có dữ liệu demo thành công (`now at version v7`), backfill đúng (58/73 hóa đơn có `ten_chu_ho` — các hóa đơn còn lại thuộc căn chưa có chủ hộ; 3/3 phản ánh có `ten_nguoi_gui`); dựng mới từ V1 với seed (yêu cầu xe mẫu căn 1205 và 603) và đi hết luồng giao diện: cư dân gửi gia hạn kèm tệp (`.exe` bị từ chối, PDF được nhận), đăng ký xe sai/đúng, phản ánh rỗng/rác/hợp lệ; BQL duyệt, từ chối (lý do quá ngắn bị 422), chuyển đi căn 1205 có nợ (chặn khi chưa xác nhận → bảo lưu → thành công), ẩn danh theo NĐ 13 (CCCD/SĐT = NULL, hóa đơn giữ tên chủ hộ, 4 dòng nhật ký kiểm toán), rate limit 429 sau 5 phản ánh, cư dân gọi API admin 403. Danh sách vấn đề của trình duyệt chỉ gồm các phản hồi 422 chủ ý khi thử lỗi; không có lỗi JavaScript. Ảnh chụp: `bluemoon-ux/p3-*.png`.

### 2.8 Đợt 4 (2026-12-02): `ApartmentValidationErrorsTest` (2) — lỗi kiểm tra theo trường của API căn hộ

| Test | Kiểm tra | Kết quả |
|---|---|---|
| `invalidApartmentFormReportsEveryFieldInVietnamese` | `POST /api/admin/apartments` với `soCan` rỗng, `tang` = 99, `dienTich` = 0 → 400 với mảng `errors` có đủ ba trường, mỗi trường có `code` và thông điệp tiếng Việt (“Vui lòng nhập thông tin này”, “Giá trị tối đa là 30”, …); không lưu căn nào | PASS |
| `tooLongNoteIsReportedAsMaxLength` | `ghiChu` dài hơn 255 ký tự → `errors[].message` = “Tối đa 255 ký tự” | PASS |

---

## 3. Báo cáo Smoke Test trên Docker (dựng mới, đợt 3 — 2026-12-02)

Môi trường: máy **HH315**, Docker Desktop, nhánh `feat/bluemoon-revisions`. Smoke Test chạy trên **ngăn xếp riêng** dựng mới hoàn toàn (`docker compose up --build`, volume MySQL trống, tên dự án/cổng khác để không đụng CSDL demo đang dùng: giao diện `13000`, API `18080`, MySQL `13307`; thêm `CORS_ORIGINS` cho cổng 13000). Flyway: `Successfully applied 7 migrations to schema bluemoon_db, now at version v7`; `DataSeeder`: “đã nạp 214 căn hộ, 75 cư dân, 72 hóa đơn, 51 thanh toán”; cả 3 container `Up (healthy)`.

Trình duyệt: Chrome headless (CDP), ảnh chụp lưu ở `bluemoon-ux/p4-*.png` (13 ảnh) và, cho đợt 4, `bluemoon-ux/p5-*.png` (6 ảnh trước, 18 ảnh sau) và một lượt duyệt 21 màn hình × 2 khổ (1440 px và 400 px).

### 3.1 Bảng kết quả

| # | Bước | Cách kiểm | Kết quả đo được | Đạt? |
|---|---|---|---|---|
| ST-01 | Health backend | `GET /actuator/health` | HTTP **200**, `{"status":"UP"}` | Đạt |
| ST-02 | Health API nghiệp vụ | `GET /api/health` | HTTP **200**, `status=UP`, `service=bluemoon-backend` | Đạt |
| ST-03 | Đăng nhập admin | `POST /api/auth/login` `{admin, Admin@123}` | HTTP **200**, có JWT; `1205` và `603` / `Cudan@123` cũng đăng nhập được | Đạt |
| ST-04 | Thống kê tổng quan | `GET /api/admin/stats/overview` | HTTP **200**; số liệu seed sạch ở bảng 3.2 | Đạt |
| ST-05 | Danh sách căn hộ | `GET /api/admin/apartments` | HTTP **200**, **214** phần tử | Đạt |
| ST-06 | Chưa đăng nhập | `GET /api/admin/apartments` không header | HTTP **401** | Đạt |
| ST-07 | RBAC cư dân | token `1205`, gọi `/api/admin/apartments` | HTTP **403** | Đạt |
| ST-08 | Cổng cư dân | `GET /api/resident/invoices` token `1205` | HTTP **200**, **3** hóa đơn (T10, T11, quỹ vì người nghèo) | Đạt |
| ST-09 | Xuất Excel hóa đơn | `GET /api/admin/export/invoices` | HTTP **200**, OOXML, `hoa-don.xlsx`, 2 byte đầu `PK`, **6606–6609** byte | Đạt |
| ST-10 | Xuất Excel thanh toán | `GET /api/admin/export/payments` | HTTP **200**, `thanh-toan.xlsx`, `PK`, **6673** byte | Đạt |
| ST-11 | Thanh toán 2 đợt | `POST /api/admin/payments` trên `HD-T11-2026-1007` (căn 1007, tổng 2.323.000 đ) | nộp **1.161.500** `TIEN_MAT` → `NOP_MOT_PHAN` (201); nộp nốt **1.161.500** `CHUYEN_KHOAN` mã `SMOKE-P6-1` → `DA_NOP` (201); nộp thêm 1.000 → **409** “Hóa đơn đã được thanh toán đủ” | Đạt |
| ST-12 | Frontend tĩnh | `GET /login.html`, `/admin.html`, `/resident.html`, `/js/admin.js`, `/js/resident.js`, `/js/ui.js`, `/css/style.css` | tất cả HTTP **200** | Đạt |
| ST-13 | Thông báo tự động khi xử lý yêu cầu xe | Cư dân `1205` gửi gia hạn xe 29B1-114.14 (kèm PDF) và đăng ký mới 30K-123.45; BQL từ chối yêu cầu mới (kèm lý do) và duyệt gia hạn | số thông báo của căn 1205: **5 → 5** sau khi gửi (chưa quyết định) → **7** sau quyết định; 2 thông báo mới `CHUNG`: “Yêu cầu xe đã được duyệt: gia hạn xe 29B1-114.14” (hiệu lực đến 2027-12-02) và “Yêu cầu xe bị từ chối: đăng ký mới xe 30K-123.45” (nêu đúng lý do). Hiển thị trong “Thông báo” của cư dân (ảnh `p4-resident-notifications-decisions`, `p4-m-resident-notifications-decisions`) | Đạt |
| ST-14 | Phân trang phía trình duyệt | Admin → Căn hộ | ban đầu **25** dòng, “Hiển thị 25 / 214”; bấm “Hiện thêm” → **50** dòng, “Hiển thị 50 / 214” (ảnh `p4-admin-apartments-paged`) | Đạt |
| ST-15 | URL ghi lại căn đang mở | `#people` → mở căn 1205 | URL thành `#people?canHoId=73`; tải lại trang → ngăn chi tiết vẫn mở đúng căn; đóng ngăn → URL về `#people` (ảnh `p4-people-url-writeback-*`) | Đạt |
| ST-16 | Giao diện 400 px | Chrome 400 px, 21 màn hình quản trị/cư dân | `scrollWidth = 400` ở cả 21 màn hình, **không tràn ngang**; riêng tab “Yêu cầu xe” thanh trạng thái tự cuộn ngang trong khung (chủ ý, kiểm tra tay bằng ảnh `p4-m-admin-vehicle-requests`). Console: 0 lỗi/cảnh báo ngoài ý muốn | Đạt |
| ST-17 | Căn hộ: KPI, thẻ, ngăn sửa (đợt 4) | Admin → Căn hộ trên stack dựng mới | KPI **214** căn / **21** đang ở / **11** cho thuê / **182** trống (30 tầng · 18.588 m²); ngăn căn 1205 có Thông tin, Cư dân 3, Phương tiện 3, Công nợ, Xóa căn hộ; sửa với tầng = 99 → lỗi dưới ô “Giá trị tối đa là 30”; sửa hợp lệ → “Đã cập nhật căn 1205”, API trả đúng `ghiChu`; thêm căn 2909 → 215 (Trống 183); xóa căn 2909 → 214; lọc `KIOT` ở tầng 1 → 8 thẻ; tìm “1205” → 1 thẻ (ảnh `p5-after-apartments-*`) | Đạt |
| ST-18 | Hóa đơn: bảng điều khiển theo kỳ (đợt 4) | Admin → Hóa đơn & Thanh toán | Mặc định T11/2026: Phải thu **77.480.500 đ**, Đã thu **20.628.250 đ**, tỉ lệ **26,6 %**, **27** căn còn nợ; thanh phân đoạn Tất cả 32 · Chưa nộp 23 · Một phần 4 · Đã nộp 5; T10: 82.143.500 / 69.451.250 / 84,5 % / 7 căn; lọc “Chưa nộp” → 23 dòng; liên kết cũ `#invoices?trangThai=CON_NO` → tất cả đợt, 34/34 hóa đơn, còn nợ **69.444.500 đ** (ảnh `p5-after-invoices-*`) | Đạt |
| ST-19 | Ghi nhận thanh toán từ ngăn chi tiết (đợt 4) | Ngăn hóa đơn căn PH3001 (6.136.000 đ) → “Ghi nhận thanh toán” 100.000 đ | “Đã ghi nhận 100.000 đ”; trạng thái “Nộp một phần”, tiến độ 1,6 %, 1 dòng lịch sử; API: `daThanhToan = 100000`, `NOP_MOT_PHAN`. Bản đồ nợ: 214 ô, 32 ô có hóa đơn. Tab Lịch sử thanh toán 25 dòng. Xuất Excel `hoa-don.xlsx` 200, `PK`, 6609 byte | Đạt |
| ST-20 | Nhãn “Căn X” và 400 px (đợt 4) | Admin → Thông báo; Chrome 400 px | Thông báo riêng căn 1205 có huy hiệu “Căn 1205”; `scrollWidth = 400` ở 7 màn hình mới (căn hộ, hóa đơn, thông báo, ngăn hóa đơn, bản đồ nợ, ngăn căn, biểu mẫu sửa). Console chỉ có đúng 1 phản hồi 400 chủ ý (sửa căn với tầng = 99), không lỗi JavaScript | Đạt |

### 3.2 Số liệu `GET /api/admin/stats/overview` trên CSDL **mới seed** (trước ST-11, ST-13)

Hai lượt chạy dựng mới cho cùng số liệu. Muốn quay lại số này: `docker compose down -v && docker compose up -d`.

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
| `tongHoaDon` | 72 |
| `hoaDonChuaNop` | 26 |
| `hoaDonNopMotPhan` | 8 |
| `hoaDonDaNop` | 38 |
| `tongPhaiThu` | 160.664.000 |
| `tongDaThu` | 91.119.500 |
| `tongConNo` | 69.544.500 |
| `tyLeThu` | 56,71 % |
| `phanAnhMoi` | 1 |
| `phanAnhDangXuLy` | 1 |

Xe đang hiệu lực: 38 + 9 = **47**. Hóa đơn: T10 (32) + T11 (32) + quỹ vì người nghèo (8) = **72**; quỹ chỉ có hóa đơn ở 8 căn đã đóng góp.

Theo đợt:

| `maDot` | Số HĐ | Phải thu | Đã thu | Số hộ `DA_NOP` |
|---|---:|---:|---:|---:|
| `DG-NGHEO-2026` | 8 | 1.040.000 | 1.040.000 | 8 |
| `T11-2026` | 32 | 77.480.500 | 20.628.250 | 5 |
| `T10-2026` | 32 | 82.143.500 | 69.451.250 | 25 |

Số căn có yêu cầu xe chờ duyệt trên seed: 2 (603 và 1205), thể hiện ở huy hiệu “2” của tab Yêu cầu xe.

---

## 4. Ma trận phủ yêu cầu → test case

| Yêu cầu SRS | Test tự động | Smoke Test HH315 |
|---|---|---|
| FR-V1-01 Đăng nhập | `loginWithWrongPasswordReturns401`, `loginWithBlankFieldsReturns400` | ST-03 |
| FR-V1-02 Đổi mật khẩu | `changePasswordRequiresCurrentPassword` | — (có nút trên UI, không lặp lại trên CSDL thật) |
| FR-V1-03 Căn hộ / 30 tầng | `ApartmentRulesTest` (7), `apartmentTypeMustMatchFloor`, `duplicateApartmentNumberIsRejected`, `adminCanReadSeededData` | ST-05 (214 căn) |
| FR-V1-04 CCCD duy nhất | `duplicateCccdIsRejected` | — |
| FR-V1-05 Chủ hộ / tạm trú | `onlyOneActiveHeadPerApartmentAndTamTruWorks` | Overview `tamTru=14`, `tamVang=1` (ST-04) |
| FR-V1-07 Khoản thu | `voluntaryFeeCannotBeMandatory`, đơn giá xe trong `adminCanReadSeededData` | — |
| FR-V1-08 / FR-V1-09 Lập hóa đơn | `generateInvoicesForNewPeriodIsIdempotentAndUsesBriefPrices`, `closedPeriodCannotGenerate` | 72 hóa đơn trên overview (ST-04, bảng 3.2) |
| FR-V1-11 Thanh toán | `HoaDonStatusTest` (3), `partialThenFullPaymentUpdatesStatus`, `overpaymentIsRejected`, `duplicateTransactionCodeIsRejected` | ST-11 (2 đợt nộp) |
| FR-V1-12 Thống kê | `adminCanReadSeededData` (`tongCanHo`, `theoDotThu`) | ST-04 |
| FR-V1-13 Excel | `excelExportReturnsXlsx` | ST-09, ST-10 |
| FR-V1-16..18 Cổng cư dân | `residentIsForbiddenFromAdminButSeesOwnData`, `residentCannotReadOtherApartmentInvoice`, `residentCanSubmitFeedback` | ST-07, ST-08 |
| FR-V2-01..04 Xe & chỉ số | `utilityReadingAmountIsComputedFromUnitPrice`; 3 xe căn 1205; generate invoice gồm phí xe | Overview 47 xe (38 + 9) |
| FR-OPS-01..02 Health / Swagger | `healthIsPublic`, `swaggerDocsArePublic` | ST-01, ST-02 |
| NFR-01..02 JWT / RBAC | `JwtServiceTest` (4), `adminEndpointWithoutTokenReturns401Json`, `invalidTokenReturns401`, test 403 cư dân | ST-06, ST-07 |
| NFR-05 Docker | — (CI `docker-validate`) | 3 container healthy; ST-12 frontend 200 |
| FR-V4-01..06 Chuyển đi / ẩn danh / nhật ký | `MoveOutApiTest` (5) | Docker 02/12: chuyển đi căn 1205 + ẩn danh NĐ 13 (ảnh `p3-moveout-*`, `p3-anonymise-*`) |
| FR-V5-01..06 Yêu cầu xe + thông báo tự động | `VehicleRequestApiTest` (7), `VehicleRequestNotificationTest` (2) | Docker 02/12: hàng đợi duyệt, gia hạn kèm tệp (ảnh `p3-admin-vehicle-queue`, `p3-resident-renew-*`); ST-13: thông báo 5 → 7 (ảnh `p4-resident-notifications-decisions`) |
| FR-V6-01..05 Kiểm tra phản ánh | `FeedbackValidatorTest` (24), `FeedbackApiTest` (6) | Docker 02/12: lỗi theo ô, 429 (ảnh `p3-resident-feedback-*`) |

**Độ phủ:** mọi yêu cầu chức năng V1/V2 trong SRS đều có ít nhất một test tự động hoặc một bước Smoke (thường là cả hai). FR-V1-06 (cấp tài khoản) được phủ trực tiếp bởi `AccountFundRulesApiTest` (từ bản 2026-12-02) và qua đăng nhập `1205`/`603`. FR-V1-14 (gửi thông báo) được phủ khi cư dân đọc được thông báo seed. NFR-06 (sao lưu) là quy ước vận hành, không có test tự động.

---

> **Ghi chú:** số liệu mục 3 là của lần dựng mới ngày 02/12/2026 (72 hóa đơn, 3 hóa đơn cho căn 1205); các con số 96 hóa đơn / 55,88 % của bản 30/11/2026 đã bị thay thế khi quỹ vì người nghèo thôi lập hóa đơn hàng loạt (V4). Smoke Test chạy trên ngăn xếp riêng nên CSDL demo đang dùng của nhóm **không bị chạm tới và không cần khôi phục**.

## 5. Kết luận

Hệ thống **đạt** tiêu chí kế hoạch tại thời điểm 02/12/2026: **92/92** test JUnit 5 PASS (`mvnw clean test`, Java 25, `BUILD SUCCESS`) và toàn bộ 16 bước Smoke Test trên bản Docker dựng mới PASS. Các giao dịch thử (`SMOKE-P6-1`, hóa đơn `HD-T11-2026-1007`) nằm trong ngăn xếp thử nghiệm đã bị hủy cùng volume; CSDL demo của nhóm không bị ảnh hưởng.

Cổng chất lượng thường trực: job GitHub Actions `backend-test` chạy `mvn -B test` trên mọi push `main` / `feat/**` và mọi pull request vào `main` (xem [04-Team-Workflow-and-Demo.md](04-Team-Workflow-and-Demo.md) và [`.github/workflows/ci.yml`](../.github/workflows/ci.yml)).
