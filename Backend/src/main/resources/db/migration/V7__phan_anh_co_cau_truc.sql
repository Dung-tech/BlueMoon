-- V7: Phản ánh có cấu trúc: vị trí xảy ra (bắt buộc) và ngày xảy ra (tùy chọn).
-- V7: Structured feedback: location (required) and date of the incident (optional).
ALTER TABLE phan_anh ADD COLUMN vi_tri VARCHAR(20) NOT NULL DEFAULT 'KHAC';
ALTER TABLE phan_anh ADD COLUMN ngay_xay_ra DATE NULL;