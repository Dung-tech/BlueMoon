-- V2: mỗi căn hộ một tài khoản; tên đăng nhập = số căn; bắt đổi mật khẩu lần đầu.
-- One account per apartment; username = apartment code; forced password change on first login.
ALTER TABLE tai_khoan ADD COLUMN can_ho_id BIGINT NULL;
ALTER TABLE tai_khoan ADD COLUMN must_change_password BIT(1) NOT NULL DEFAULT b'0';

-- Backfill: tài khoản cư dân hiện có của chủ hộ -> căn hộ chủ hộ đang cư trú.
UPDATE tai_khoan
SET can_ho_id = (SELECT ct.can_ho_id FROM cu_tru ct
                 WHERE ct.cu_dan_id = tai_khoan.cu_dan_id AND ct.la_chu_ho = 1 AND ct.den_ngay IS NULL
                 ORDER BY ct.id LIMIT 1)
WHERE vai_tro = 'RESIDENT' AND cu_dan_id IS NOT NULL;

-- Tên đăng nhập = số căn (ví dụ 1205, K01, PH3001).
UPDATE tai_khoan
SET ten_dang_nhap = (SELECT c.so_can FROM can_ho c WHERE c.id = tai_khoan.can_ho_id)
WHERE can_ho_id IS NOT NULL;

ALTER TABLE tai_khoan ADD CONSTRAINT uk_tai_khoan_can_ho UNIQUE (can_ho_id);
ALTER TABLE tai_khoan ADD CONSTRAINT fk_tai_khoan_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id);
