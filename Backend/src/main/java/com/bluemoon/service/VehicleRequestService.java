package com.bluemoon.service;

import com.bluemoon.domain.*;
import com.bluemoon.dto.FieldIssue;
import com.bluemoon.dto.Requests.DangKyXeRequest;
import com.bluemoon.dto.Responses.DangKyXeRes;
import com.bluemoon.dto.Responses.YeuCauXeRes;
import com.bluemoon.exception.ApiException;
import com.bluemoon.exception.ValidationApiException;
import com.bluemoon.repository.*;
import com.bluemoon.security.AppUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Yêu cầu xe của cư dân: đăng ký mới, gia hạn (bắt buộc đính kèm biểu mẫu), hủy. Yêu cầu chỉ là "đề nghị": bản ghi
 * dang_ky_xe (và vì vậy phí gửi xe) chỉ thay đổi khi Ban quản trị DUYỆT. Ban quản trị vẫn có thể thêm / xóa xe trực tiếp.
 * Resident vehicle requests: new, renew (form file required), cancel. A request is only a proposal: dang_ky_xe, and
 * therefore the parking fee, changes only when BQL approves. BQL can still add / remove vehicles directly.
 */
@Service
public class VehicleRequestService {
    private static final Pattern PLATE = Pattern.compile("^[0-9A-Z][0-9A-Z.\\-]{3,14}$");
    private static final int MAX_PENDING_PER_APARTMENT = 10;
    private static final int RENEW_YEARS = 1;

    /** Dữ liệu biểu mẫu thô từ cư dân / raw form values from the resident. */
    public record Form(String loaiYeuCau, Long dangKyXeId, String bienSo, String loaiXe, String hangXe, String mauXe,
                       Long cuDanId, String ghiChu) {
    }

    /** Tệp tải lên / uploaded file. */
    public record Upload(String name, String contentType, byte[] data) {
    }

    public record FileData(String name, String contentType, byte[] data) {
    }

    private final YeuCauXeRepository repo;
    private final YeuCauXeTepRepository tepRepo;
    private final DangKyXeRepository xeRepo;
    private final CuTruRepository cuTruRepo;
    private final TaiKhoanRepository taiKhoanRepo;
    private final CanHoRepository canHoRepo;
    private final CuDanRepository cuDanRepo;
    private final VehicleService vehicles;
    private final AuditService audit;
    private final ThongBaoRepository thongBaoRepo;
    private final long maxFileBytes;

    public VehicleRequestService(YeuCauXeRepository repo, YeuCauXeTepRepository tepRepo, DangKyXeRepository xeRepo,
                                 CuTruRepository cuTruRepo, TaiKhoanRepository taiKhoanRepo, CanHoRepository canHoRepo,
                                 CuDanRepository cuDanRepo, VehicleService vehicles, AuditService audit,
                                 ThongBaoRepository thongBaoRepo,
                                 @Value("${app.vehicle-request.max-file-bytes:2097152}") long maxFileBytes) {
        this.repo = repo;
        this.tepRepo = tepRepo;
        this.xeRepo = xeRepo;
        this.cuTruRepo = cuTruRepo;
        this.taiKhoanRepo = taiKhoanRepo;
        this.canHoRepo = canHoRepo;
        this.cuDanRepo = cuDanRepo;
        this.vehicles = vehicles;
        this.audit = audit;
        this.thongBaoRepo = thongBaoRepo;
        this.maxFileBytes = maxFileBytes;
    }

    // ---------------- Cư dân / Resident ----------------

    @Transactional(readOnly = true)
    public List<YeuCauXeRes> listForApartment(Long canHoId) {
        return repo.search(canHoId, null, null, PageRequest.of(0, 100)).stream().map(YeuCauXeRes::of).toList();
    }

    @Transactional
    public YeuCauXeRes submit(Long canHoId, AppUser user, Form f, Upload file) {
        CanHo c = canHoRepo.findById(canHoId).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ"));
        List<FieldIssue> issues = new ArrayList<>();
        YeuCauXe.Loai loai = FeedbackValidator.parseEnum(YeuCauXe.Loai.class, f.loaiYeuCau());
        if (loai == null) {
            issues.add(new FieldIssue("loaiYeuCau", f.loaiYeuCau() == null || f.loaiYeuCau().isBlank() ? "REQUIRED" : "INVALID",
                    "Vui lòng chọn loại yêu cầu (đăng ký mới, gia hạn hoặc hủy)"));
        }
        if (repo.countByCanHoIdAndTrangThai(canHoId, YeuCauXe.TrangThai.CHO_DUYET) >= MAX_PENDING_PER_APARTMENT) {
            issues.add(new FieldIssue("loaiYeuCau", "TOO_MANY_PENDING",
                    "Căn hộ đang có quá nhiều yêu cầu chờ duyệt (tối đa " + MAX_PENDING_PER_APARTMENT + ")"));
        }
        YeuCau y = new YeuCau();
        if (loai == YeuCauXe.Loai.DANG_KY_MOI) {
            validateNew(c, f, issues, y);
        } else if (loai != null) {
            validateTarget(c, f, loai, issues, y);
        }
        if (f.ghiChu() != null && f.ghiChu().strip().length() > 500) {
            issues.add(new FieldIssue("ghiChu", "TOO_LONG", "Ghi chú tối đa 500 ký tự"));
        }
        boolean hasFile = file != null && file.data() != null && file.data().length > 0;
        if (loai == YeuCauXe.Loai.GIA_HAN && !hasFile) {
            issues.add(new FieldIssue("tep", "REQUIRED", "Gia hạn cần đính kèm biểu mẫu đã điền (PDF hoặc ảnh PNG/JPG)"));
        }
        if (hasFile) {
            String problem = fileProblem(file);
            if (problem != null) issues.add(new FieldIssue("tep", "INVALID_FILE", problem));
        }
        if (!issues.isEmpty()) {
            throw new ValidationApiException(issues);
        }
        TaiKhoan sender = taiKhoanRepo.findById(user.id()).orElse(null);
        YeuCauXe e = new YeuCauXe();
        e.setCanHo(c);
        e.setLoaiYeuCau(loai);
        e.setDangKyXe(y.target);
        e.setBienSo(y.bienSo);
        e.setLoaiXe(y.loaiXe);
        e.setHangXe(y.hangXe);
        e.setMauXe(y.mauXe);
        e.setCuDan(y.owner);
        e.setGhiChu(f.ghiChu() == null || f.ghiChu().isBlank() ? null : f.ghiChu().strip());
        e.setNguoiGuiId(user.id());
        e.setNguoiGui(sender == null ? user.username() : sender.getHoTen());
        if (hasFile) e.setTenTep(safeName(file.name()));
        e = repo.save(e);
        if (hasFile) {
            YeuCauXeTep t = new YeuCauXeTep();
            t.setYeuCauXe(e);
            t.setTenTep(safeName(file.name()));
            t.setLoaiNoiDung(detectType(file.data()));
            t.setKichThuoc(file.data().length);
            t.setNoiDung(file.data());
            tepRepo.save(t);
        }
        return YeuCauXeRes.of(e);
    }

    /** Cư dân rút lại yêu cầu đang chờ / resident withdraws a pending request. */
    @Transactional
    public YeuCauXeRes withdraw(Long id, Long canHoId) {
        YeuCauXe y = get(id);
        if (!y.getCanHo().getId().equals(canHoId)) {
            throw new ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "Yêu cầu không thuộc căn hộ của bạn");
        }
        if (y.getTrangThai() != YeuCauXe.TrangThai.CHO_DUYET) {
            throw ApiException.conflict("Chỉ rút lại được yêu cầu đang chờ duyệt");
        }
        y.setTrangThai(YeuCauXe.TrangThai.DA_HUY);
        return YeuCauXeRes.of(y);
    }

    @Transactional(readOnly = true)
    public FileData file(Long id, Long onlyCanHoId) {
        YeuCauXe y = get(id);
        if (onlyCanHoId != null && !y.getCanHo().getId().equals(onlyCanHoId)) {
            throw new ApiException(org.springframework.http.HttpStatus.FORBIDDEN, "Yêu cầu không thuộc căn hộ của bạn");
        }
        YeuCauXeTep t = tepRepo.findByYeuCau(id).orElseThrow(() -> ApiException.notFound("Yêu cầu này không có tệp đính kèm"));
        return new FileData(t.getTenTep(), t.getLoaiNoiDung(), t.getNoiDung());
    }

    // ---------------- Ban quản trị / BQL ----------------

    @Transactional(readOnly = true)
    public List<YeuCauXeRes> listAll(YeuCauXe.TrangThai trangThai, YeuCauXe.Loai loai, Long canHoId) {
        return repo.search(canHoId, trangThai, loai, PageRequest.of(0, 300)).stream().map(YeuCauXeRes::of).toList();
    }

    @Transactional
    public YeuCauXeRes approve(Long id, AppUser actor) {
        YeuCauXe y = repo.findDetail(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy yêu cầu #" + id));
        requirePending(y);
        LocalDate today = LocalDate.now();
        String what;
        switch (y.getLoaiYeuCau()) {
            case DANG_KY_MOI -> {
                if (xeRepo.existsByBienSoAndDenNgayIsNull(y.getBienSo())) {
                    throw ApiException.conflict("Biển số " + y.getBienSo() + " hiện đã được đăng ký, không thể duyệt");
                }
                DangKyXeRes created = vehicles.create(new DangKyXeRequest(y.getCanHo().getId(),
                        y.getCuDan() == null ? null : y.getCuDan().getId(), y.getBienSo(), y.getLoaiXe(),
                        y.getHangXe(), y.getMauXe(), today));
                y.setDangKyXe(xeRepo.getReferenceById(created.id()));
                what = "đăng ký mới xe " + y.getBienSo();
            }
            case GIA_HAN -> {
                DangKyXe x = activeTarget(y);
                LocalDate base = x.getHetHan() != null && x.getHetHan().isAfter(today) ? x.getHetHan() : today;
                x.setHetHan(base.plusYears(RENEW_YEARS));
                what = "gia hạn xe " + x.getBienSo() + " đến " + x.getHetHan();
            }
            case HUY -> {
                DangKyXe x = activeTarget(y);
                x.setDenNgay(today);
                what = "hủy đăng ký xe " + x.getBienSo();
            }
            default -> throw ApiException.badRequest("Loại yêu cầu không hợp lệ");
        }
        y.setTrangThai(YeuCauXe.TrangThai.DA_DUYET);
        stamp(y, actor);
        audit.record("DUYET_YEU_CAU_XE", "YEU_CAU_XE", y.getId(), y.getCanHo(), "Duyệt " + what, actor.id());
        notifyResident(y, actor, "Yêu cầu xe đã được duyệt: " + describe(y),
                "Ban quản trị đã duyệt yêu cầu " + describe(y) + " (gửi lúc " + sentAt(y) + "). Thay đổi có hiệu lực từ hôm nay: " + what + ".");
        return YeuCauXeRes.of(y);
    }

    @Transactional
    public YeuCauXeRes reject(Long id, String lyDo, AppUser actor) {
        YeuCauXe y = repo.findDetail(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy yêu cầu #" + id));
        requirePending(y);
        String reason = lyDo == null ? "" : lyDo.strip();
        if (reason.length() < 5) {
            throw new ValidationApiException(List.of(new FieldIssue("lyDo", "REQUIRED", "Vui lòng nhập lý do từ chối (tối thiểu 5 ký tự)")));
        }
        y.setTrangThai(YeuCauXe.TrangThai.TU_CHOI);
        y.setLyDoTuChoi(reason.length() > 500 ? reason.substring(0, 500) : reason);
        stamp(y, actor);
        audit.record("TU_CHOI_YEU_CAU_XE", "YEU_CAU_XE", y.getId(), y.getCanHo(),
                "Từ chối " + y.getLoaiYeuCau() + " xe " + y.getBienSo() + ": " + reason, actor.id());
        notifyResident(y, actor, "Yêu cầu xe bị từ chối: " + describe(y),
                "Ban quản trị đã từ chối yêu cầu " + describe(y) + " (gửi lúc " + sentAt(y) + "). Lý do: " + y.getLyDoTuChoi()
                        + ". Bạn có thể gửi lại yêu cầu mới sau khi chỉnh sửa.");
        return YeuCauXeRes.of(y);
    }

    // ---------------- nội bộ / internals ----------------

    /** "đăng ký mới xe 29A-777.77" / "gia hạn xe …" / "hủy đăng ký xe …" */
    private static String describe(YeuCauXe y) {
        String verb = switch (y.getLoaiYeuCau()) {
            case DANG_KY_MOI -> "đăng ký mới";
            case GIA_HAN -> "gia hạn";
            case HUY -> "hủy đăng ký";
        };
        return verb + " xe " + y.getBienSo();
    }

    private static String sentAt(YeuCauXe y) {
        return y.getCreatedAt() == null ? "—" : java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                .format(y.getCreatedAt().atOffset(ZoneOffset.UTC).atZoneSameInstant(java.time.ZoneId.of("Asia/Bangkok")));
    }

    /**
     * Thông báo riêng cho căn hộ (hiện trong "Thông báo" của cư dân). Loại CHUNG vì ràng buộc ck_thong_bao_loai của V1.
     * In-app notice addressed to the apartment; CHUNG because of the V1 CHECK constraint.
     */
    private void notifyResident(YeuCauXe y, AppUser actor, String title, String body) {
        ThongBao t = new ThongBao();
        t.setTieuDe(title.length() > 200 ? title.substring(0, 200) : title);
        t.setNoiDung(body.length() > 4000 ? body.substring(0, 4000) : body);
        t.setLoai(ThongBao.Loai.CHUNG);
        t.setCanHo(y.getCanHo());
        if (actor != null && actor.id() != null) t.setNguoiTao(taiKhoanRepo.getReferenceById(actor.id()));
        thongBaoRepo.save(t);
    }

    private YeuCauXe get(Long id) {
        return repo.findDetail(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy yêu cầu #" + id));
    }

    private static void requirePending(YeuCauXe y) {
        if (y.getTrangThai() != YeuCauXe.TrangThai.CHO_DUYET) {
            throw ApiException.conflict("Yêu cầu này đã được xử lý (" + y.getTrangThai() + ")");
        }
    }

    private static void stamp(YeuCauXe y, AppUser actor) {
        y.setNguoiDuyetId(actor.id());
        y.setNguoiDuyet(actor.username());
        y.setNgayDuyet(LocalDateTime.now(ZoneOffset.UTC));
    }

    private DangKyXe activeTarget(YeuCauXe y) {
        DangKyXe x = y.getDangKyXe();
        if (x == null || x.getDenNgay() != null) {
            throw ApiException.conflict("Xe của yêu cầu đã được hủy đăng ký trước đó, không thể thực hiện");
        }
        return x;
    }

    /** Giá trị đã chuẩn hóa sau khi kiểm tra / normalised values collected while validating. */
    private static final class YeuCau {
        DangKyXe target;
        String bienSo;
        DangKyXe.LoaiXe loaiXe;
        String hangXe;
        String mauXe;
        CuDan owner;
    }

    private void validateNew(CanHo c, Form f, List<FieldIssue> issues, YeuCau out) {
        String plate = f.bienSo() == null ? "" : VehicleService.normalize(f.bienSo());
        if (plate.isEmpty()) {
            issues.add(new FieldIssue("bienSo", "REQUIRED", "Vui lòng nhập biển số xe"));
        } else if (!PLATE.matcher(plate).matches()) {
            issues.add(new FieldIssue("bienSo", "INVALID", "Biển số không hợp lệ (4–15 ký tự gồm chữ, số, dấu chấm, gạch ngang)"));
        } else if (xeRepo.existsByBienSoAndDenNgayIsNull(plate)) {
            issues.add(new FieldIssue("bienSo", "DUPLICATE", "Biển số " + plate + " đang được đăng ký trong hệ thống"));
        } else if (repo.existsByLoaiYeuCauAndBienSoAndTrangThai(YeuCauXe.Loai.DANG_KY_MOI, plate, YeuCauXe.TrangThai.CHO_DUYET)) {
            issues.add(new FieldIssue("bienSo", "PENDING", "Biển số " + plate + " đã có yêu cầu đăng ký đang chờ duyệt"));
        }
        out.bienSo = plate;
        DangKyXe.LoaiXe loaiXe = FeedbackValidator.parseEnum(DangKyXe.LoaiXe.class, f.loaiXe());
        if (loaiXe == null) {
            issues.add(new FieldIssue("loaiXe", f.loaiXe() == null || f.loaiXe().isBlank() ? "REQUIRED" : "INVALID", "Vui lòng chọn loại xe (xe máy hoặc ô tô)"));
        }
        out.loaiXe = loaiXe;
        out.hangXe = blankToNull(f.hangXe());
        out.mauXe = blankToNull(f.mauXe());
        if (out.hangXe != null && out.hangXe.length() > 60) issues.add(new FieldIssue("hangXe", "TOO_LONG", "Hãng xe tối đa 60 ký tự"));
        if (out.mauXe != null && out.mauXe.length() > 30) issues.add(new FieldIssue("mauXe", "TOO_LONG", "Màu xe tối đa 30 ký tự"));
        if (f.cuDanId() != null) {
            boolean member = cuTruRepo.findActiveByCanHo(c.getId()).stream().anyMatch(t -> t.getCuDan().getId().equals(f.cuDanId()));
            if (!member) {
                issues.add(new FieldIssue("cuDanId", "INVALID", "Chủ xe phải là thành viên đang cư trú của căn hộ"));
            } else {
                out.owner = cuDanRepo.getReferenceById(f.cuDanId());
            }
        }
    }

    private void validateTarget(CanHo c, Form f, YeuCauXe.Loai loai, List<FieldIssue> issues, YeuCau out) {
        if (f.dangKyXeId() == null) {
            issues.add(new FieldIssue("dangKyXeId", "REQUIRED", "Vui lòng chọn xe cần " + (loai == YeuCauXe.Loai.HUY ? "hủy" : "gia hạn")));
            out.bienSo = "";
            out.loaiXe = DangKyXe.LoaiXe.XE_MAY;
            return;
        }
        DangKyXe x = xeRepo.findById(f.dangKyXeId()).orElse(null);
        if (x == null || !x.getCanHo().getId().equals(c.getId())) {
            issues.add(new FieldIssue("dangKyXeId", "INVALID", "Không tìm thấy xe này trong căn hộ của bạn"));
            out.bienSo = "";
            out.loaiXe = DangKyXe.LoaiXe.XE_MAY;
            return;
        }
        out.target = x;
        out.bienSo = x.getBienSo();
        out.loaiXe = x.getLoaiXe();
        out.hangXe = x.getHangXe();
        out.mauXe = x.getMauXe();
        out.owner = x.getCuDan();
        if (x.getDenNgay() != null) {
            issues.add(new FieldIssue("dangKyXeId", "ENDED", "Xe " + x.getBienSo() + " đã được hủy đăng ký"));
        } else if (repo.existsByDangKyXeIdAndTrangThai(x.getId(), YeuCauXe.TrangThai.CHO_DUYET)) {
            issues.add(new FieldIssue("dangKyXeId", "PENDING", "Xe " + x.getBienSo() + " đã có yêu cầu đang chờ duyệt"));
        }
    }

    private String fileProblem(Upload f) {
        if (f.data().length > maxFileBytes) {
            return "Tệp quá lớn (tối đa " + (maxFileBytes / 1024 / 1024) + " MB)";
        }
        String name = f.name() == null ? "" : f.name().toLowerCase(Locale.ROOT);
        if (!(name.endsWith(".pdf") || name.endsWith(".png") || name.endsWith(".jpg") || name.endsWith(".jpeg"))) {
            return "Chỉ nhận tệp PDF, PNG hoặc JPG";
        }
        String type = detectType(f.data());
        if (type == null) {
            return "Nội dung tệp không phải PDF, PNG hoặc JPG hợp lệ";
        }
        boolean pdfName = name.endsWith(".pdf");
        if (pdfName != type.equals("application/pdf")) {
            return "Phần mở rộng tệp không khớp với nội dung tệp";
        }
        return null;
    }

    /** Nhận dạng theo chữ ký đầu tệp (không tin tên tệp) / sniff by magic bytes. */
    static String detectType(byte[] d) {
        if (d.length >= 5 && d[0] == '%' && d[1] == 'P' && d[2] == 'D' && d[3] == 'F' && d[4] == '-') return "application/pdf";
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G') return "image/png";
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "image/jpeg";
        return null;
    }

    private static String safeName(String name) {
        String n = name == null ? "bieu-mau" : name.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[^\\p{L}\\p{N}._ -]", "_").strip();
        if (n.isEmpty()) n = "bieu-mau";
        return n.length() > 120 ? n.substring(n.length() - 120) : n;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}