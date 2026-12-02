package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.PhanAnh;
import com.bluemoon.domain.TaiKhoan;
import com.bluemoon.domain.ThongBao;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.dto.FieldIssue;
import com.bluemoon.exception.ApiException;
import com.bluemoon.exception.ValidationApiException;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.PhanAnhRepository;
import com.bluemoon.repository.TaiKhoanRepository;
import com.bluemoon.repository.ThongBaoRepository;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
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
    private final ObjectProvider<FeedbackAiScreener> aiScreener;
    private final int rateLimitMax;
    private final int rateWindowMinutes;

    public CommunicationService(ThongBaoRepository thongBaoRepo, PhanAnhRepository phanAnhRepo,
                                CanHoRepository canHoRepo, TaiKhoanRepository taiKhoanRepo,
                                ObjectProvider<FeedbackAiScreener> aiScreener,
                                @Value("${app.feedback.rate-limit-max:5}") int rateLimitMax,
                                @Value("${app.feedback.rate-window-minutes:10}") int rateWindowMinutes) {
        this.thongBaoRepo = thongBaoRepo;
        this.phanAnhRepo = phanAnhRepo;
        this.canHoRepo = canHoRepo;
        this.taiKhoanRepo = taiKhoanRepo;
        this.aiScreener = aiScreener;
        this.rateLimitMax = rateLimitMax;
        this.rateWindowMinutes = rateWindowMinutes;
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

    /**
     * Gửi phản ánh: kiểm tra từng trường (HTTP 422, không lưu gì nếu sai) -> giới hạn tần suất (429) -> chống trùng (422).
     * Submit feedback: per-field validation (422, nothing saved when invalid) -> rate limit (429) -> duplicate check (422).
     */
    @Transactional
    public PhanAnhRes submitFeedback(PhanAnhRequest r, Long taiKhoanId, CanHo canHo) {
        List<FieldIssue> issues = new ArrayList<>(FeedbackValidator.validate(r, LocalDate.now()));
        if (issues.isEmpty()) {
            FeedbackAiScreener ai = aiScreener.getIfAvailable();
            if (ai != null) issues.addAll(ai.screen(r));
        }
        if (!issues.isEmpty()) {
            throw new ValidationApiException(issues);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        long recent = phanAnhRepo.countByNguoiGuiIdAndCreatedAtAfter(taiKhoanId, now.minusMinutes(rateWindowMinutes));
        if (recent >= rateLimitMax) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Bạn đã gửi " + recent + " phản ánh trong " + rateWindowMinutes
                    + " phút qua. Vui lòng đợi một lúc rồi gửi tiếp (tối đa " + rateLimitMax + " phản ánh mỗi " + rateWindowMinutes + " phút)");
        }
        String title = FeedbackValidator.normalize(r.tieuDe());
        String body = r.noiDung().strip();
        String fingerprint = FeedbackValidator.normalize(body).toLowerCase();
        boolean duplicate = phanAnhRepo.findRecentByNguoiGui(taiKhoanId, now.minusHours(24)).stream()
                .anyMatch(p -> FeedbackValidator.normalize(p.getTieuDe()).equalsIgnoreCase(title)
                        && FeedbackValidator.normalize(p.getNoiDung()).toLowerCase().equals(fingerprint));
        if (duplicate) {
            throw new ValidationApiException(List.of(new FieldIssue("noiDung", "DUPLICATE",
                    "Bạn đã gửi phản ánh giống hệt trong 24 giờ qua, không cần gửi lại")));
        }
        TaiKhoan tk = taiKhoanRepo.findById(taiKhoanId).orElseThrow(() -> ApiException.notFound("Không tìm thấy tài khoản"));
        PhanAnh p = new PhanAnh();
        p.setTieuDe(title);
        p.setNoiDung(body);
        p.setDanhMuc(PhanAnh.DanhMuc.valueOf(r.danhMuc().strip()));
        p.setViTri(PhanAnh.ViTri.valueOf(r.viTri().strip()));
        p.setNgayXayRa(r.ngayXayRa() == null || r.ngayXayRa().isBlank() ? null : LocalDate.parse(r.ngayXayRa().strip()));
        p.setTrangThai(PhanAnh.TrangThai.MOI);
        p.setCanHo(canHo);
        p.setNguoiGui(tk);
        p.setTenNguoiGui(tk.getHoTen());
        p.setSoCanGui(canHo == null ? null : canHo.getSoCan());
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
