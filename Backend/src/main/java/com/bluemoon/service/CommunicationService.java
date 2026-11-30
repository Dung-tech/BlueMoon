package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.PhanAnh;
import com.bluemoon.domain.ThongBao;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.PhanAnhRepository;
import com.bluemoon.repository.TaiKhoanRepository;
import com.bluemoon.repository.ThongBaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Thông báo và phản ánh / Notifications and feedback.
 */
@Service
public class CommunicationService {
    private final ThongBaoRepository thongBaoRepo;
    private final PhanAnhRepository phanAnhRepo;
    private final CanHoRepository canHoRepo;
    private final TaiKhoanRepository taiKhoanRepo;

    public CommunicationService(ThongBaoRepository thongBaoRepo, PhanAnhRepository phanAnhRepo,
                                CanHoRepository canHoRepo, TaiKhoanRepository taiKhoanRepo) {
        this.thongBaoRepo = thongBaoRepo;
        this.phanAnhRepo = phanAnhRepo;
        this.canHoRepo = canHoRepo;
        this.taiKhoanRepo = taiKhoanRepo;
    }

    @Transactional(readOnly = true)
    public List<ThongBaoRes> listNotifications() {
        return thongBaoRepo.findAllNewest().stream().map(ThongBaoRes::of).toList();
    }

    @Transactional(readOnly = true)
    public List<ThongBaoRes> notificationsFor(Long canHoId) {
        return thongBaoRepo.findForCanHo(canHoId).stream().map(ThongBaoRes::of).toList();
    }

    /** canHoId = null: gửi toàn chung cư / whole building. */
    @Transactional
    public ThongBaoRes createNotification(ThongBaoRequest r, Long nguoiTaoId) {
        ThongBao t = new ThongBao();
        t.setTieuDe(r.tieuDe().trim());
        t.setNoiDung(r.noiDung().trim());
        t.setLoai(r.loai());
        if (r.canHoId() != null) {
            t.setCanHo(canHoRepo.findById(r.canHoId()).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ")));
        }
        taiKhoanRepo.findById(nguoiTaoId).ifPresent(t::setNguoiTao);
        return ThongBaoRes.of(thongBaoRepo.save(t));
    }

    @Transactional
    public void deleteNotification(Long id) {
        if (!thongBaoRepo.existsById(id)) throw ApiException.notFound("Không tìm thấy thông báo");
        thongBaoRepo.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<PhanAnhRes> listFeedback(PhanAnh.TrangThai trangThai) {
        return phanAnhRepo.search(trangThai).stream().map(PhanAnhRes::of).toList();
    }

    @Transactional(readOnly = true)
    public List<PhanAnhRes> feedbackOf(Long taiKhoanId) {
        return phanAnhRepo.findByNguoiGui(taiKhoanId).stream().map(PhanAnhRes::of).toList();
    }

    @Transactional
    public PhanAnhRes submitFeedback(PhanAnhRequest r, Long taiKhoanId, CanHo canHo) {
        PhanAnh p = new PhanAnh();
        p.setTieuDe(r.tieuDe().trim());
        p.setNoiDung(r.noiDung().trim());
        p.setDanhMuc(r.danhMuc());
        p.setTrangThai(PhanAnh.TrangThai.MOI);
        p.setCanHo(canHo);
        p.setNguoiGui(taiKhoanRepo.findById(taiKhoanId).orElseThrow(() -> ApiException.notFound("Không tìm thấy tài khoản")));
        return PhanAnhRes.of(phanAnhRepo.save(p));
    }

    /** Ban quản trị xử lý phản ánh / admin updates status and reply. */
    @Transactional
    public PhanAnhRes updateFeedback(Long id, PhanAnhUpdateRequest r) {
        PhanAnh p = phanAnhRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy phản ánh"));
        p.setTrangThai(r.trangThai());
        p.setPhanHoi(r.phanHoi());
        phanAnhRepo.flush();
        return PhanAnhRes.of(p);
    }
}
