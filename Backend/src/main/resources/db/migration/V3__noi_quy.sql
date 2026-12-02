-- V3: nội quy tòa nhà do Ban quản trị soạn, cư dân chỉ đọc / building rules, admin-edited, residents read-only.
CREATE TABLE noi_quy (
    id          BIGINT        NOT NULL AUTO_INCREMENT,
    tieu_de     VARCHAR(200)  NOT NULL,
    noi_dung    VARCHAR(4000) NOT NULL,
    thu_tu      INT           NOT NULL DEFAULT 0,
    hieu_luc    BIT(1)        NOT NULL DEFAULT b'1',
    created_at  DATETIME(6)   NOT NULL,
    updated_at  DATETIME(6)   NOT NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Một dòng giữ chỗ; nội dung nội quy chung sẽ soạn sau / one placeholder line, real content comes later.
INSERT INTO noi_quy (tieu_de, noi_dung, thu_tu, hieu_luc, created_at, updated_at)
VALUES ('Nội quy tòa nhà BlueMoon', 'Nội dung nội quy chung của tòa nhà sẽ được Ban quản trị cập nhật.', 1, b'1', NOW(6), NOW(6));
