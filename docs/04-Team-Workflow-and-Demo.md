# Quy trình nhóm và kịch bản Demo cuối kỳ — BlueMoon

**Phiên bản:** 1.0 — 30/11/2026 (Asia/Bangkok)  
**Repo:** [Dung-tech/BlueMoon](https://github.com/Dung-tech/BlueMoon)  
**Nhánh làm việc hiện tại:** `feat/rebuild-clean` (commit triển khai `df8f73b`)  
**Nhánh `main`:** vẫn đang ở commit lịch sử `b49e763` cho đến khi nhóm mở và merge Pull Request

---

## 1. Quy trình Git của nhóm

### 1.1 Mô hình nhánh

```mermaid
flowchart LR
  main[main — nhánh ổn định để nộp / demo]
  feat[feat/ten-viec — phát triển]
  fix[fix/ten-loi — sửa lỗi]
  docs[docs/ten-tai-lieu — chỉ sửa hồ sơ]
  feat --> PR[Pull Request vào main]
  fix --> PR
  docs --> PR
  PR --> CI[GitHub Actions CI phải xanh]
  CI --> Review[Ít nhất 1 thành viên review]
  Review --> main
```

- **`main`:** luôn chạy được (`docker compose up --build -d` + test xanh). Không commit trực tiếp lên `main`.
- **`feat/**`:** một nhánh cho một nhóm việc (ví dụ `feat/rebuild-clean`). Đặt tên ngắn, không dấu.
- **`fix/**`:** sửa lỗi trên cơ sở đã merge.
- **Không** force-push lên `main`. Không commit file `.env`, `mysql/data`, hay `target/`.

Nhánh `feat/rebuild-clean` đã chứa bản Spring Boot 3 + MySQL 8 + HTML/JS + Docker. Khi nhóm thống nhất, hãy mở PR:

[https://github.com/Dung-tech/BlueMoon/compare/main...feat/rebuild-clean](https://github.com/Dung-tech/BlueMoon/compare/main...feat/rebuild-clean)

### 1.2 Quy trình Pull Request

1. Kéo `main` mới nhất, tạo nhánh, làm việc, chạy `cd Backend && mvn test` (hoặc Maven trong Docker) trước khi đẩy.
2. Push nhánh và mở PR vào `main`. Mô tả PR: mục tiêu, màn hình/API đụng tới, cách kiểm thử.
3. **Cổng CI:** workflow [`.github/workflows/ci.yml`](../.github/workflows/ci.yml) chạy khi:
   - `push` lên `main` hoặc `feat/**`
   - `pull_request` vào `main`
4. Hai job phải xanh mới được merge:
   - **`backend-test`:** `ubuntu-latest`, `actions/checkout@v4`, `actions/setup-java@v4` (Temurin 25 LTS, cache Maven), `mvn -B test` trong thư mục `Backend/`, tải Surefire XML lên artifact (`if: always()`).
   - **`docker-validate`:** `docker compose --env-file .env.example config --quiet`, kiểm tra Dockerfile Backend/FrontEnd và cú pháp `FrontEnd/nginx.conf` (`nginx -t` trong image `nginx:1.27-alpine`).
5. Ít nhất một thành viên khác review (đặc biệt các chỗ đụng thanh toán, phân quyền, migration Flyway).
6. Merge (squash hoặc merge commit — thống nhất một kiểu trong nhóm). Xóa nhánh feature trên origin sau khi merge.

### 1.3 Quy ước commit

Dùng tiền tố ngắn, tiếng Anh hoặc tiếng Việt đều được nhưng **thống nhất một kiểu** trong cùng nhánh:

| Tiền tố | Khi nào dùng |
|---|---|
| `feat:` | Tính năng mới |
| `fix:` | Sửa lỗi |
| `docs:` | Chỉ tài liệu (`docs/`, README) |
| `test:` | Chỉ thêm/sửa test |
| `chore:` | CI, Docker, cấu hình không đổi hành vi nghiệp vụ |
| `refactor:` | Đổi code không đổi hành vi |

Ví dụ đã dùng: `feat: rebuild BlueMoon with Spring Boot 3, MySQL 8 + Flyway, pure HTML/JS, and Docker`.

Mỗi commit: đủ nhỏ để review; không nhét secret; không commit `target/`, `.env`, log, dữ liệu MySQL cục bộ. `start-project.bat` / `stop-project.bat` đã có trong `.gitignore` (script máy cá nhân).

### 1.4 Bảo mật `.env` và xoay secret cũ trên `main`

**Bắt buộc với mọi thành viên:**

1. Sao chép `.env.example` thành `.env` (file này **không** được commit — `.gitignore` đã loại `.env` và `.env.*`, chỉ giữ `.env.example`).
2. Đổi `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`, và `JWT_SECRET` (chuỗi ngẫu nhiên **tối thiểu 32 ký tự**).
3. Không dán secret vào issue, PR, slide, hay tin nhắn nhóm công khai.
4. `application.properties` chỉ đọc biến môi trường, không chứa mật khẩu thật.

**Xoay secret lịch sử trên `main`:** các mật khẩu cơ sở dữ liệu, cấu hình mail và JWT secret **từng bị commit** trong lịch sử Git của nhánh `main` (trước bản rebuild). Việc dọn lịch sử Git là tùy nhóm (và cần thỏa thuận vì rewrite lịch sử), nhưng **đổi (xoay vòng) các mật khẩu/secret đó là bắt buộc** dù lịch sử còn file cũ — coi như secret đã lộ. Sau khi đổi, cập nhật `.env` cục bộ của từng thành viên, không commit giá trị mới.

Mật khẩu tài khoản demo (`Admin@123`, `Cudan@123`) chỉ dùng để chấm/demo. Nếu triển khai thật hoặc quay video công khai, hãy đổi ngay sau buổi bảo vệ.

---

## 2. Kịch bản Demo 10 phút cuối kỳ

Diễn thử đủ một lượt trước buổi bảo vệ. Máy demo cần Docker Desktop đã `docker compose up -d` và 3 container `healthy`.

### 2.1 Địa chỉ và tài khoản — dùng đúng các giá trị này

| Hạng mục | Giá trị |
|---|---|
| Giao diện web | [http://localhost:3000](http://localhost:3000) |
| Swagger UI | [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html) (cũng mở được qua cổng 3000) |
| Health | [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health) · `/api/health` |
| MySQL (nếu GV hỏi) | `localhost:3307` |
| Ban quản trị | `admin` / `Admin@123` |
| Cư dân (căn **1205**) | `1205` / `Cudan@123` (tên đăng nhập = số căn) |
| Cư dân thứ hai (căn **603**) | `603` / `Cudan@123` |

Nếu dữ liệu đã bị sửa (ví dụ hóa đơn `HD-DG-NGHEO-2026-1007` đã `DA_NOP` vì lần Smoke Test 30/11/2026), reset trước buổi demo:

```powershell
docker compose down -v
docker compose up -d
```

Đợi `docker compose ps` báo cả ba `healthy` rồi mới bắt đầu tính giờ.

### 2.2 Kịch bản theo phút (khoảng 10 phút)

| Phút | Việc làm | Điểm gây ấn tượng |
|---|---|---|
| **0:00–0:45** | Mở `http://localhost:3000`, chỉ nhanh 3 container healthy (hoặc health `UP`). Giới thiệu: chung cư BlueMoon 30 tầng, Spring Boot 3 + MySQL 8 + Flyway + HTML/JS + Docker, 13 bảng, JWT/RBAC. | Stack chạy thật, không slide suông. |
| **0:45–2:00** | Đăng nhập `admin` / `Admin@123` (nút demo trên form). Vào **Tổng quan**. Chỉ các số **thật**: 214 căn (21 đang ở, 11 cho thuê, 182 trống — nếu chưa reset, đọc đúng số trên màn hình), 75 cư dân, tạm trú/tạm vắng, 47 xe (38 máy + 9 ô tô), 96 hóa đơn, phải thu / đã thu / còn nợ / tỷ lệ thu, biểu đồ theo đợt `T10-2026`, `T11-2026`, `DG-NGHEO-2026`. | Đúng luồng 4 của đề: thống kê không phải số cứng. |
| **2:00–3:00** | Màn **Căn hộ**: lọc tầng 30 — toàn `PENTHOUSE`; lọc tầng 1 — ki-ốt. Mở căn **1205** (62 m², chủ hộ Nguyễn Văn An). Nhắc quy tắc loại căn khớp tầng. | Khớp đề 30 tầng, không phải dữ liệu “10×5”. |
| **3:00–4:00** | **Cư dân & Cư trú:** tìm “Nguyễn Văn An”, chỉ quan hệ chủ hộ / vợ chồng / con, loại cư trú. Nói rõ ràng buộc *một chủ hộ hiệu lực / căn* (cột sinh `chu_ho_hieu_luc`). | Đúng yêu cầu hộ khẩu, tạm trú, tạm vắng. |
| **4:00–5:30** | **Khoản thu & Đợt thu:** chỉ đúng biểu phí đề bài (5.000 đ/m² dịch vụ, 7.000 đ/m² quản lý, xe máy 70.000, ô tô 1.200.000, điện 3.500, nước 15.000, internet 200.000, quỹ vì người nghèo tự nguyện). **Hóa đơn & Thanh toán:** mở một hóa đơn `CHUA_NOP` (tránh hóa đơn đã nộp hết). Ghi nhận nộp một phần → trạng thái `Nộp một phần`; nộp nốt → `Đã nộp`. | V1 thu phí + chuyển trạng thái thật. |
| **5:30–6:30** | **Phương tiện & Tiện ích:** căn 1205 có **2 xe máy + 1 ô tô**. Nói khi lập hóa đơn tháng, phí xe và chỉ số điện/nước/internet được cộng tự động (V2). Có thể mở Swagger `POST /api/admin/invoices/generate` và giải thích tính idempotent (gọi lại không nhân đôi hóa đơn). | V2 không phải stub. |
| **6:30–7:15** | Bấm xuất **Excel** hóa đơn và thanh toán (tải `hoa-don.xlsx`, `thanh-toan.xlsx`), mở nhanh file trên máy. | File OOXML thật, không phải nút chết. |
| **7:15–8:15** | Đăng xuất, đăng nhập `1205` / `Cudan@123`. Bốn màn: căn 1205, hóa đơn của đúng căn, 3 xe, thông báo + gửi phản ánh. | Cổng cư dân đủ dùng. |
| **8:15–9:15** | Mở Swagger, Authorize bằng JWT admin (hoặc chỉ gọi không token): `GET /api/admin/apartments` không token → 401; với token cư dân `1205` → **403**; `/api/resident/invoices` → 200. | RBAC rõ, đúng NFR. |
| **9:15–10:00** | Chốt: Flyway V1–V7 + `validate`, 92/92 JUnit, CI GitHub Actions, hồ sơ SRS/SDD/Test trong `docs/`. Trả lời câu hỏi. Nếu còn 30 giây: chỉ ERD hoặc Sequence thanh toán trong SDD (GitHub preview). | Hồ sơ KTPM + code + test là một bộ. |

### 2.3 Việc nên tránh lúc demo

- Đừng xóa căn đang có cư dân hoặc xóa hóa đơn đã có thanh toán (hệ thống sẽ trả 409 — chỉ làm nếu muốn minh họa ràng buộc, và nói trước).
- Đừng nộp vượt số còn nợ (bị 400) trừ khi cố ý khoe kiểm tra dữ liệu.
- Đừng `docker compose down -v` giữa buổi.
- Đừng mở nhầm `.env` trên máy chiếu.

### 2.4 Phương án dự phòng

Quay sẵn 1 video 8–10 phút theo đúng kịch bản trên (màn hình máy HH315). Chụp thêm: Tổng quan, căn 1205, hóa đơn đổi trạng thái, file Excel, trang cư dân, Swagger 401/403, `docker compose ps`. Để trong thư mục nhóm **ngoài Git** (tránh đẩy file nặng lên repo trừ khi giảng viên yêu cầu).

---

## 3. Việc còn lại của nhóm (không nằm trong bản rebuild)

- Mở PR `feat/rebuild-clean` → `main` sau khi rà soát `docs/` và CI.
- Phân công ai trình bày từng phút demo; ai trực Docker khi bảo vệ.
- Xoay secret cũ trên lịch sử `main` (mục 1.4).
- Slide thuyết trình (nếu môn yêu cầu) — có thể chèn ảnh sơ đồ Mermaid xuất từ SRS/SDD.
- Nếu giảng viên bắt buộc frontend React đúng chữ đề, nhóm cần có luận điểm (HTML/JS thuần + Nginx, API Spring Boot không đổi) hoặc kế hoạch bổ sung — hiện tại sản phẩm chạy đúng stack đã thống nhất khi rebuild.

---

*Hết tài liệu quy trình và demo. Mục lục bộ hồ sơ: [README.md](README.md).*
