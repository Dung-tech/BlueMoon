-- V5: Chuyển đi (move-out) theo phương án kết hợp: giữ dữ liệu kế toán gắn với căn hộ (kèm tên chủ hộ tại thời điểm đó),
--     cho phép xóa tài khoản đăng nhập mà không mất phản ánh, ghi nhật ký kiểm toán và hồ sơ chuyển đi / ẩn danh hóa.
-- V5: Hybrid move-out: keep billing data tied to the apartment (with a head-name snapshot), allow removing the login
--     without losing feedback, plus an audit log and a move-out / anonymisation record.

-- 1) Ảnh chụp tên chủ hộ trên hóa đơn (chứng từ kế toán giữ 5–10 năm) / head-name snapshot on invoices
ALTER TABLE hoa_don ADD COLUMN ten_chu_ho VARCHAR(100) NULL;
UPDATE hoa_don h
    JOIN (SELECT ct.can_ho_id, MIN(cd.ho_ten) AS ho_ten
          FROM cu_tru ct JOIN cu_dan cd ON cd.id = ct.cu_dan_id
          WHERE ct.la_chu_ho = 1 AND ct.den_ngay IS NULL
          GROUP BY ct.can_ho_id) x ON x.can_ho_id = h.can_ho_id
SET h.ten_chu_ho = x.ho_ten;

-- 2) Phản ánh: người gửi có thể NULL (tài khoản đã xóa) + ảnh chụp tên / số căn
ALTER TABLE phan_anh MODIFY nguoi_gui_id BIGINT NULL;
ALTER TABLE phan_anh ADD COLUMN ten_nguoi_gui VARCHAR(100) NULL;
ALTER TABLE phan_anh ADD COLUMN so_can_gui VARCHAR(20) NULL;
UPDATE phan_anh p JOIN tai_khoan t ON t.id = p.nguoi_gui_id SET p.ten_nguoi_gui = t.ho_ten;
UPDATE phan_anh p JOIN can_ho c ON c.id = p.can_ho_id SET p.so_can_gui = c.so_can;

-- 3) Hồ sơ chuyển đi / Move-out record (kiêm bằng chứng đã kiểm tra công nợ)
CREATE TABLE chuyen_di (
    id                   BIGINT        NOT NULL AUTO_INCREMENT,
    can_ho_id            BIGINT        NOT NULL,
    so_can               VARCHAR(20)   NOT NULL,
    ten_chu_ho           VARCHAR(100)  NULL,
    ngay_chuyen_di       DATE          NOT NULL,
    no_con_lai           DECIMAL(15,2) NOT NULL DEFAULT 0,
    so_hoa_don_no        INT           NOT NULL DEFAULT 0,
    xac_nhan_no          VARCHAR(20)   NOT NULL,
    ghi_chu_no           VARCHAR(500)  NULL,
    so_cu_tru_ket_thuc   INT           NOT NULL DEFAULT 0,
    so_xe_ket_thuc       INT           NOT NULL DEFAULT 0,
    so_yeu_cau_xe_huy    INT           NOT NULL DEFAULT 0,
    tai_khoan_da_xoa     VARCHAR(50)   NULL,
    nguoi_thuc_hien_id   BIGINT        NULL,
    nguoi_thuc_hien      VARCHAR(100)  NULL,
    han_luu_tru          DATE          NOT NULL,
    da_an_danh           BIT(1)        NOT NULL DEFAULT b'0',
    ngay_an_danh         DATETIME(6)   NULL,
    ly_do_an_danh        VARCHAR(30)   NULL,
    ghi_chu_an_danh      VARCHAR(500)  NULL,
    created_at           DATETIME(6)   NOT NULL,
    updated_at           DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_chuyen_di_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT fk_chuyen_di_nguoi FOREIGN KEY (nguoi_thuc_hien_id) REFERENCES tai_khoan (id) ON DELETE SET NULL,
    CONSTRAINT ck_chuyen_di_xac_nhan CHECK (xac_nhan_no IN ('KHONG_NO','BAO_LUU_NO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_chuyen_di_can_ho ON chuyen_di (can_ho_id);

-- Những cư dân thuộc hộ tại thời điểm chuyển đi (để ẩn danh đúng người) / household members at move-out
CREATE TABLE chuyen_di_cu_dan (
    chuyen_di_id BIGINT NOT NULL,
    cu_dan_id    BIGINT NOT NULL,
    PRIMARY KEY (chuyen_di_id, cu_dan_id),
    CONSTRAINT fk_cdcd_chuyen_di FOREIGN KEY (chuyen_di_id) REFERENCES chuyen_di (id) ON DELETE CASCADE,
    CONSTRAINT fk_cdcd_cu_dan FOREIGN KEY (cu_dan_id) REFERENCES cu_dan (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4) Nhật ký kiểm toán (không xóa, chỉ thêm) / append-only audit log
CREATE TABLE nhat_ky_kiem_toan (
    id                  BIGINT        NOT NULL AUTO_INCREMENT,
    thoi_diem           DATETIME(6)   NOT NULL,
    hanh_dong           VARCHAR(40)   NOT NULL,
    doi_tuong           VARCHAR(30)   NOT NULL,
    doi_tuong_id        BIGINT        NULL,
    can_ho_id           BIGINT        NULL,
    so_can              VARCHAR(20)   NULL,
    chi_tiet            VARCHAR(1000) NULL,
    nguoi_thuc_hien_id  BIGINT        NULL,
    nguoi_thuc_hien     VARCHAR(100)  NULL,
    created_at          DATETIME(6)   NOT NULL,
    updated_at          DATETIME(6)   NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_nhat_ky_thoi_diem ON nhat_ky_kiem_toan (thoi_diem);
CREATE INDEX idx_nhat_ky_can_ho ON nhat_ky_kiem_toan (can_ho_id);