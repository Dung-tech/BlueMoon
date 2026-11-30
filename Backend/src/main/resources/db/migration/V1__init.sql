-- =====================================================================
-- BlueMoon — Lược đồ CSDL 13 bảng (MySQL 8, utf8mb4, thời điểm UTC)
-- BlueMoon — 13-table schema (MySQL 8, utf8mb4, UTC timestamps)
-- =====================================================================

-- 1. Căn hộ / Apartments (30 tầng: 1 ki-ốt, 2-5 dịch vụ-kỹ thuật, 6-29 căn hộ, 30 penthouse)
CREATE TABLE can_ho (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    so_can      VARCHAR(20)  NOT NULL,
    tang        INT          NOT NULL,
    dien_tich   DECIMAL(8,2) NOT NULL,
    loai_can    VARCHAR(20)  NOT NULL,
    trang_thai  VARCHAR(20)  NOT NULL,
    ghi_chu     VARCHAR(255) NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_can_ho_so_can UNIQUE (so_can),
    CONSTRAINT ck_can_ho_tang CHECK (tang BETWEEN 1 AND 30),
    CONSTRAINT ck_can_ho_dien_tich CHECK (dien_tich > 0),
    CONSTRAINT ck_can_ho_loai CHECK (loai_can IN ('KIOT','DICH_VU','CAN_HO','PENTHOUSE')),
    CONSTRAINT ck_can_ho_trang_thai CHECK (trang_thai IN ('TRONG','DANG_O','CHO_THUE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_can_ho_tang ON can_ho (tang);

-- 2. Cư dân / Residents
CREATE TABLE cu_dan (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    ho_ten         VARCHAR(100) NOT NULL,
    ngay_sinh      DATE         NULL,
    gioi_tinh      VARCHAR(10)  NULL,
    cccd           VARCHAR(20)  NULL,
    so_dien_thoai  VARCHAR(20)  NULL,
    email          VARCHAR(120) NULL,
    nghe_nghiep    VARCHAR(100) NULL,
    que_quan       VARCHAR(150) NULL,
    created_at     DATETIME(6)  NOT NULL,
    updated_at     DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_cu_dan_cccd UNIQUE (cccd),
    CONSTRAINT ck_cu_dan_gioi_tinh CHECK (gioi_tinh IS NULL OR gioi_tinh IN ('NAM','NU','KHAC'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_cu_dan_ho_ten ON cu_dan (ho_ten);

-- 3. Cư trú (hộ khẩu, thường trú / tạm trú / tạm vắng) / Residency history
CREATE TABLE cu_tru (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    cu_dan_id       BIGINT       NOT NULL,
    can_ho_id       BIGINT       NOT NULL,
    la_chu_ho       BIT(1)       NOT NULL DEFAULT b'0',
    quan_he_chu_ho  VARCHAR(20)  NOT NULL,
    loai_cu_tru     VARCHAR(20)  NOT NULL,
    tu_ngay         DATE         NOT NULL,
    den_ngay        DATE         NULL,
    ghi_chu         VARCHAR(255) NULL,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    -- Mỗi căn chỉ có tối đa 1 chủ hộ đang hiệu lực / at most one active head per apartment
    chu_ho_hieu_luc BIGINT GENERATED ALWAYS AS (IF(la_chu_ho = 1 AND den_ngay IS NULL, can_ho_id, NULL)) STORED,
    PRIMARY KEY (id),
    CONSTRAINT fk_cu_tru_cu_dan FOREIGN KEY (cu_dan_id) REFERENCES cu_dan (id),
    CONSTRAINT fk_cu_tru_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT uk_cu_tru_chu_ho_hieu_luc UNIQUE (chu_ho_hieu_luc),
    CONSTRAINT ck_cu_tru_quan_he CHECK (quan_he_chu_ho IN ('CHU_HO','VO_CHONG','CON','BO_ME','ANH_CHI_EM','NGUOI_THUE','KHAC')),
    CONSTRAINT ck_cu_tru_loai CHECK (loai_cu_tru IN ('THUONG_TRU','TAM_TRU','TAM_VANG')),
    CONSTRAINT ck_cu_tru_ngay CHECK (den_ngay IS NULL OR den_ngay >= tu_ngay)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_cu_tru_can_ho_hieu_luc ON cu_tru (can_ho_id, den_ngay);
CREATE INDEX idx_cu_tru_cu_dan_hieu_luc ON cu_tru (cu_dan_id, den_ngay);

-- 4. Đăng ký xe (V2) / Vehicle registrations
CREATE TABLE dang_ky_xe (
    id                BIGINT      NOT NULL AUTO_INCREMENT,
    can_ho_id         BIGINT      NOT NULL,
    cu_dan_id         BIGINT      NULL,
    bien_so           VARCHAR(20) NOT NULL,
    loai_xe           VARCHAR(20) NOT NULL,
    hang_xe           VARCHAR(60) NULL,
    mau_xe            VARCHAR(30) NULL,
    tu_ngay           DATE        NOT NULL,
    den_ngay          DATE        NULL,
    created_at        DATETIME(6) NOT NULL,
    updated_at        DATETIME(6) NOT NULL,
    -- Biển số đang hiệu lực là duy nhất / active plate must be unique
    bien_so_hieu_luc  VARCHAR(20) GENERATED ALWAYS AS (IF(den_ngay IS NULL, bien_so, NULL)) STORED,
    PRIMARY KEY (id),
    CONSTRAINT fk_xe_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT fk_xe_cu_dan FOREIGN KEY (cu_dan_id) REFERENCES cu_dan (id),
    CONSTRAINT uk_xe_bien_so_hieu_luc UNIQUE (bien_so_hieu_luc),
    CONSTRAINT ck_xe_loai CHECK (loai_xe IN ('XE_MAY','O_TO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_xe_can_ho ON dang_ky_xe (can_ho_id, den_ngay);

-- 5. Tài khoản / Accounts (chỉ lưu BCrypt hash / only BCrypt hashes are stored)
CREATE TABLE tai_khoan (
    id                  BIGINT       NOT NULL AUTO_INCREMENT,
    ten_dang_nhap       VARCHAR(50)  NOT NULL,
    mat_khau_hash       VARCHAR(100) NOT NULL,
    ho_ten              VARCHAR(100) NOT NULL,
    email               VARCHAR(120) NULL,
    vai_tro             VARCHAR(20)  NOT NULL,
    kich_hoat           BIT(1)       NOT NULL DEFAULT b'1',
    cu_dan_id           BIGINT       NULL,
    lan_dang_nhap_cuoi  DATETIME(6)  NULL,
    created_at          DATETIME(6)  NOT NULL,
    updated_at          DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_tai_khoan_ten UNIQUE (ten_dang_nhap),
    CONSTRAINT uk_tai_khoan_cu_dan UNIQUE (cu_dan_id),
    CONSTRAINT fk_tai_khoan_cu_dan FOREIGN KEY (cu_dan_id) REFERENCES cu_dan (id) ON DELETE SET NULL,
    CONSTRAINT ck_tai_khoan_vai_tro CHECK (vai_tro IN ('ADMIN','RESIDENT'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 6. Thông báo / Notifications (can_ho_id NULL = gửi toàn chung cư / whole building)
CREATE TABLE thong_bao (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    tieu_de       VARCHAR(200)  NOT NULL,
    noi_dung      VARCHAR(4000) NOT NULL,
    loai          VARCHAR(20)   NOT NULL,
    can_ho_id     BIGINT        NULL,
    nguoi_tao_id  BIGINT        NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_thong_bao_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id) ON DELETE CASCADE,
    CONSTRAINT fk_thong_bao_nguoi_tao FOREIGN KEY (nguoi_tao_id) REFERENCES tai_khoan (id) ON DELETE SET NULL,
    CONSTRAINT ck_thong_bao_loai CHECK (loai IN ('CHUNG','THU_PHI','KHAN_CAP','SU_KIEN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_thong_bao_created ON thong_bao (created_at);

-- 7. Phản ánh / Feedback & service requests
CREATE TABLE phan_anh (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    tieu_de       VARCHAR(200)  NOT NULL,
    noi_dung      VARCHAR(4000) NOT NULL,
    danh_muc      VARCHAR(20)   NOT NULL,
    trang_thai    VARCHAR(20)   NOT NULL,
    phan_hoi      VARCHAR(4000) NULL,
    can_ho_id     BIGINT        NULL,
    nguoi_gui_id  BIGINT        NOT NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_phan_anh_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT fk_phan_anh_nguoi_gui FOREIGN KEY (nguoi_gui_id) REFERENCES tai_khoan (id),
    CONSTRAINT ck_phan_anh_danh_muc CHECK (danh_muc IN ('KY_THUAT','VE_SINH','AN_NINH','THU_PHI','KHAC')),
    CONSTRAINT ck_phan_anh_trang_thai CHECK (trang_thai IN ('MOI','DANG_XU_LY','DA_XU_LY','TU_CHOI'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_phan_anh_trang_thai ON phan_anh (trang_thai);

-- 8. Đợt thu / Collection periods
CREATE TABLE dot_thu (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    ma_dot      VARCHAR(30)  NOT NULL,
    ten         VARCHAR(150) NOT NULL,
    loai        VARCHAR(20)  NOT NULL,
    tu_ngay     DATE         NOT NULL,
    den_ngay    DATE         NOT NULL,
    han_nop     DATE         NOT NULL,
    trang_thai  VARCHAR(20)  NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_dot_thu_ma UNIQUE (ma_dot),
    CONSTRAINT ck_dot_thu_loai CHECK (loai IN ('HANG_THANG','DONG_GOP')),
    CONSTRAINT ck_dot_thu_trang_thai CHECK (trang_thai IN ('MO','DONG')),
    CONSTRAINT ck_dot_thu_ngay CHECK (den_ngay >= tu_ngay)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 9. Khoản thu / Fee catalog
CREATE TABLE khoan_thu (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    ma          VARCHAR(30)   NOT NULL,
    ten         VARCHAR(150)  NOT NULL,
    loai        VARCHAR(20)   NOT NULL,
    cach_tinh   VARCHAR(20)   NOT NULL,
    don_gia     DECIMAL(15,2) NOT NULL,
    don_vi      VARCHAR(30)   NOT NULL,
    bat_buoc    BIT(1)        NOT NULL,
    kich_hoat   BIT(1)        NOT NULL DEFAULT b'1',
    mo_ta       VARCHAR(500)  NULL,
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_khoan_thu_ma UNIQUE (ma),
    CONSTRAINT ck_khoan_thu_loai CHECK (loai IN ('DICH_VU','QUAN_LY','GUI_XE','DIEN','NUOC','INTERNET','DONG_GOP')),
    CONSTRAINT ck_khoan_thu_cach_tinh CHECK (cach_tinh IN ('THEO_M2','THEO_XE','THEO_CHI_SO','CO_DINH','TU_NGUYEN')),
    CONSTRAINT ck_khoan_thu_don_gia CHECK (don_gia >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 13. Chỉ số tiện ích (V2) / Utility meter readings — tạo trước vì chi_tiet_hoa_don tham chiếu
CREATE TABLE chi_so_tien_ich (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    can_ho_id       BIGINT        NOT NULL,
    dot_thu_id      BIGINT        NOT NULL,
    loai            VARCHAR(20)   NOT NULL,
    chi_so_cu       DECIMAL(12,2) NOT NULL DEFAULT 0,
    chi_so_moi      DECIMAL(12,2) NOT NULL DEFAULT 0,
    so_tien         DECIMAL(15,2) NOT NULL,
    ma_hoa_don_ncc  VARCHAR(50)   NULL,
    ghi_chu         VARCHAR(255)  NULL,
    created_at      DATETIME(6)   NOT NULL,
    updated_at      DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_chi_so_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT fk_chi_so_dot_thu FOREIGN KEY (dot_thu_id) REFERENCES dot_thu (id),
    CONSTRAINT uk_chi_so UNIQUE (can_ho_id, dot_thu_id, loai),
    CONSTRAINT ck_chi_so_loai CHECK (loai IN ('DIEN','NUOC','INTERNET')),
    CONSTRAINT ck_chi_so_gia_tri CHECK (chi_so_moi >= chi_so_cu AND so_tien >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 10. Hóa đơn / Invoices (mỗi căn một hóa đơn mỗi đợt / one per apartment per period)
CREATE TABLE hoa_don (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    ma_hoa_don     VARCHAR(40)   NOT NULL,
    can_ho_id      BIGINT        NOT NULL,
    dot_thu_id     BIGINT        NOT NULL,
    tong_tien      DECIMAL(15,2) NOT NULL DEFAULT 0,
    da_thanh_toan  DECIMAL(15,2) NOT NULL DEFAULT 0,
    trang_thai     VARCHAR(20)   NOT NULL,
    han_nop        DATE          NOT NULL,
    ghi_chu        VARCHAR(255)  NULL,
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_hoa_don_ma UNIQUE (ma_hoa_don),
    CONSTRAINT uk_hoa_don_can_dot UNIQUE (can_ho_id, dot_thu_id),
    CONSTRAINT fk_hoa_don_can_ho FOREIGN KEY (can_ho_id) REFERENCES can_ho (id),
    CONSTRAINT fk_hoa_don_dot_thu FOREIGN KEY (dot_thu_id) REFERENCES dot_thu (id),
    CONSTRAINT ck_hoa_don_trang_thai CHECK (trang_thai IN ('CHUA_NOP','NOP_MOT_PHAN','DA_NOP')),
    CONSTRAINT ck_hoa_don_tien CHECK (tong_tien >= 0 AND da_thanh_toan >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_hoa_don_trang_thai ON hoa_don (trang_thai);

-- 11. Chi tiết hóa đơn / Invoice lines (đơn giá được copy để hóa đơn cũ không đổi)
CREATE TABLE chi_tiet_hoa_don (
    id            BIGINT        NOT NULL AUTO_INCREMENT,
    hoa_don_id    BIGINT        NOT NULL,
    khoan_thu_id  BIGINT        NOT NULL,
    chi_so_id     BIGINT        NULL,
    mo_ta         VARCHAR(255)  NULL,
    so_luong      DECIMAL(12,2) NOT NULL,
    don_gia       DECIMAL(15,2) NOT NULL,
    thanh_tien    DECIMAL(15,2) NOT NULL,
    created_at    DATETIME(6)   NOT NULL,
    updated_at    DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_ct_hoa_don FOREIGN KEY (hoa_don_id) REFERENCES hoa_don (id) ON DELETE CASCADE,
    CONSTRAINT fk_ct_khoan_thu FOREIGN KEY (khoan_thu_id) REFERENCES khoan_thu (id),
    CONSTRAINT fk_ct_chi_so FOREIGN KEY (chi_so_id) REFERENCES chi_so_tien_ich (id) ON DELETE SET NULL,
    CONSTRAINT ck_ct_tien CHECK (so_luong >= 0 AND don_gia >= 0 AND thanh_tien >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 12. Thanh toán / Payments
CREATE TABLE thanh_toan (
    id                 BIGINT        NOT NULL AUTO_INCREMENT,
    hoa_don_id         BIGINT        NOT NULL,
    so_tien            DECIMAL(15,2) NOT NULL,
    phuong_thuc        VARCHAR(20)   NOT NULL,
    ma_giao_dich       VARCHAR(60)   NULL,
    nguoi_nop          VARCHAR(100)  NULL,
    nguoi_ghi_nhan_id  BIGINT        NULL,
    thoi_diem          DATETIME(6)   NOT NULL,
    ghi_chu            VARCHAR(255)  NULL,
    created_at         DATETIME(6)   NOT NULL,
    updated_at         DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_thanh_toan_ma_gd UNIQUE (ma_giao_dich),
    CONSTRAINT fk_tt_hoa_don FOREIGN KEY (hoa_don_id) REFERENCES hoa_don (id) ON DELETE CASCADE,
    CONSTRAINT fk_tt_nguoi_ghi_nhan FOREIGN KEY (nguoi_ghi_nhan_id) REFERENCES tai_khoan (id) ON DELETE SET NULL,
    CONSTRAINT ck_tt_phuong_thuc CHECK (phuong_thuc IN ('TIEN_MAT','CHUYEN_KHOAN','QR')),
    CONSTRAINT ck_tt_so_tien CHECK (so_tien > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
CREATE INDEX idx_thanh_toan_thoi_diem ON thanh_toan (thoi_diem);
