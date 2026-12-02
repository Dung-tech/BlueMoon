-- V4: quỹ đóng góp tự nguyện không còn lập hóa đơn hàng loạt cho mọi hộ.
-- Giữ lại hóa đơn quỹ đã có đóng góp (đưa về đúng số tiền đã đóng), xóa hóa đơn quỹ chưa có đồng nào.
-- Voluntary funds are no longer bulk-billed: keep invoices that received money (total = amount paid), drop untouched ones.
DELETE FROM hoa_don
WHERE da_thanh_toan = 0
  AND dot_thu_id IN (SELECT id FROM dot_thu WHERE loai = 'DONG_GOP');

UPDATE chi_tiet_hoa_don
SET don_gia = (SELECT h.da_thanh_toan FROM hoa_don h WHERE h.id = chi_tiet_hoa_don.hoa_don_id),
    thanh_tien = (SELECT h.da_thanh_toan FROM hoa_don h WHERE h.id = chi_tiet_hoa_don.hoa_don_id),
    mo_ta = 'Đóng góp tự nguyện'
WHERE hoa_don_id IN (SELECT h2.id FROM hoa_don h2 JOIN dot_thu d ON d.id = h2.dot_thu_id WHERE d.loai = 'DONG_GOP');

UPDATE hoa_don
SET tong_tien = da_thanh_toan, trang_thai = 'DA_NOP'
WHERE dot_thu_id IN (SELECT id FROM dot_thu WHERE loai = 'DONG_GOP');
