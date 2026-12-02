-- V6: Yêu cầu đăng ký / gia hạn / hủy xe do cư dân gửi; chỉ có hiệu lực sau khi Ban quản trị duyệt.
-- V6: Vehicle requests (new / renew / cancel) submitted by residents; effective only after BQL approval.

ALTER TABLE dang_ky_xe ADD COLUMN het_han DATE NULL;

CREATE TABLE yeu_cau_xe (
    id               BIGINT        NOT NULL AUTO_INCREMENT,
    can_ho_id        BIGINT        NOT NULL,
    loai_yeu_cau     VARCHAR(20)   NOT NULL,
    trang_thai       VARCHAR(20)   NOT NULL,
    dang_ky_xe_id    BIGINT        NULL,
    bien_so          VARCHAR(20)   NOT NULL,
    loai_xe          VARCHAR(20)   NOT NULL,
    hang_xe          VARCHAR(60)   NULL,
    mau_xe           VARCHAR(30)   NULL,
    cu_dan_id        BIGINT        NULL,
    ghi_chu          VARCHAR(500)  NULL,
    ten_tep          VARCHAR(255)  NULL,
    nguoi_gui_id     BIGINT        NULL,
    nguoi_gui        VARCHAR(100)  NULL,
    ly_do_tu_choi    VARCHAR(500)  NULL,
    nguoi_duyet_id   BIGINT        NULL,
    nguoi_duyet      VARCHAR(100)  NULL,
    ngay_duyet       DATETIME(6)   NULL,
    created_at       DATETIME(6)   NOT NULL,
    updated_at       DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_yc_xe_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT fk_yc_xe_dang_ky FOREIGN KEY (dang_ky_xe_id) REFERENCES dang_ky_xe (id) ON DELETE SET NULL,
    CONSTRAINT fk_yc_xe_cu_dan FOREIGN KEY (cu_dan_id) REFERENCES cu_dan (id) ON DELETE SET NULL,
    CONSTRAINT fk_yc_xe_nguoi_gui FOREIGN KEY (nguoi_gui_id) REFERENCES tai_khoan (id) ON DELETE SET NULL,
    CONSTRAINT fk_yc_xe_nguoi_duyet FOREIGN KEY (nguoi_duyet_id) REFERENCES tai_khoan (id) ON DELETE SET NULL,
    CONSTRAINT ck_yc_xe_loai CHECK (loai_yeu_cau IN ('DANG_KY_MOI','GIA_HAN','HUY')),
    CONSTRAINT ck_yc_xe_trang_thai CHECK (trang_thai IN ('CHO_DUYET','DA_DUYET','TU_CHOI','DA_HUY')),
    CONSTRAINT ck_yc_xe_loai_xe CHECK (loai_xe IN ('XE_MAY','O_TO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_yc_xe_trang_thai ON yeu_cau_xe (trang_thai, created_at);
CREATE INDEX idx_yc_xe_can_ho ON yeu_cau_xe (can_ho_id);

-- Tệp biểu mẫu đính kèm lưu riêng để danh sách không phải đọc nội dung tệp / attachment kept apart from the list rows
CREATE TABLE yeu_cau_xe_tep (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    yeu_cau_xe_id  BIGINT       NOT NULL,
    ten_tep        VARCHAR(255) NOT NULL,
    loai_noi_dung  VARCHAR(100) NOT NULL,
    kich_thuoc     BIGINT       NOT NULL,
    noi_dung       LONGBLOB     NOT NULL,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_yc_xe_tep UNIQUE (yeu_cau_xe_id),
    CONSTRAINT fk_yc_xe_tep FOREIGN KEY (yeu_cau_xe_id) REFERENCES yeu_cau_xe (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;