package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.NhatKyKiemToan;
import com.bluemoon.dto.Responses.NhatKyRes;
import com.bluemoon.repository.NhatKyKiemToanRepository;
import com.bluemoon.repository.TaiKhoanRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Nhật ký kiểm toán: ghi lại ai đã làm gì (chuyển đi, ẩn danh hóa, duyệt yêu cầu xe, ...). Chỉ thêm, không sửa.
 * Audit log: who did what (move-out, anonymisation, vehicle request decisions, ...). Append-only.
 */
@Service
public class AuditService {
    private final NhatKyKiemToanRepository repo;
    private final TaiKhoanRepository taiKhoanRepo;

    public AuditService(NhatKyKiemToanRepository repo, TaiKhoanRepository taiKhoanRepo) {
        this.repo = repo;
        this.taiKhoanRepo = taiKhoanRepo;
    }

    @Transactional
    public void record(String hanhDong, String doiTuong, Long doiTuongId, CanHo canHo, String chiTiet, Long actorId) {
        NhatKyKiemToan n = new NhatKyKiemToan();
        n.setThoiDiem(LocalDateTime.now(ZoneOffset.UTC));
        n.setHanhDong(hanhDong);
        n.setDoiTuong(doiTuong);
        n.setDoiTuongId(doiTuongId);
        if (canHo != null) {
            n.setCanHoId(canHo.getId());
            n.setSoCan(canHo.getSoCan());
        }
        n.setChiTiet(chiTiet == null ? null : chiTiet.length() > 1000 ? chiTiet.substring(0, 1000) : chiTiet);
        n.setNguoiThucHienId(actorId);
        if (actorId != null) {
            taiKhoanRepo.findById(actorId).ifPresent(t -> n.setNguoiThucHien(t.getHoTen()));
        }
        repo.save(n);
    }

    @Transactional(readOnly = true)
    public List<NhatKyRes> list(Long canHoId, int limit) {
        return repo.search(canHoId, PageRequest.of(0, Math.max(1, Math.min(limit, 500)))).stream()
                .map(NhatKyRes::of).toList();
    }
}
