package com.bluemoon.service;

import com.bluemoon.domain.*;
import com.bluemoon.dto.Requests.AnDanhRequest;
import com.bluemoon.dto.Requests.MoveOutRequest;
import com.bluemoon.dto.Responses.ChuyenDiRes;
import com.bluemoon.dto.Responses.HoaDonNo;
import com.bluemoon.dto.Responses.MoveOutCheck;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.*;
import com.bluemoon.security.AppUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Chuyển đi của một hộ (phương án kết hợp). Ban quản trị phải qua danh sách kiểm tra:
 * (1) công nợ: hết nợ hoặc xác nhận bảo lưu kèm ghi chú, (2) kết thúc cư trú + xe + yêu cầu xe đang chờ,
 * (3) thu hồi (xóa) tài khoản đăng nhập. Hóa đơn / thanh toán được GIỮ, gắn với căn hộ kèm tên chủ hộ tại thời điểm đó.
 * Dữ liệu cá nhân (CCCD, điện thoại, ...) chỉ bị ẩn danh bằng một thao tác riêng khi hết hạn lưu trữ hoặc theo yêu cầu
 * xóa dữ liệu (Nghị định 13/2023/NĐ-CP, Điều 16).
 *
 * Hybrid move-out: checklist-gated; billing records are retained against the apartment with a head-name snapshot;
 * personal data is anonymised by a separate admin action (retention expiry or a data-subject request).
 */
@Service
public class MoveOutService {
    static final String ANON_PERSON = "Cư dân đã ẩn danh";
    static final String ANON_HEAD = "Chủ hộ đã ẩn danh";
    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CanHoRepository canHoRepo;
    private final CuTruRepository cuTruRepo;
    private final CuDanRepository cuDanRepo;
    private final DangKyXeRepository xeRepo;
    private final HoaDonRepository hoaDonRepo;
    private final ThanhToanRepository thanhToanRepo;
    private final PhanAnhRepository phanAnhRepo;
    private final TaiKhoanRepository taiKhoanRepo;
    private final YeuCauXeRepository yeuCauXeRepo;
    private final ChuyenDiRepository chuyenDiRepo;
    private final AuditService audit;
    private final int retentionYears;

    public MoveOutService(CanHoRepository canHoRepo, CuTruRepository cuTruRepo, CuDanRepository cuDanRepo,
                          DangKyXeRepository xeRepo, HoaDonRepository hoaDonRepo, ThanhToanRepository thanhToanRepo,
                          PhanAnhRepository phanAnhRepo, TaiKhoanRepository taiKhoanRepo,
                          YeuCauXeRepository yeuCauXeRepo, ChuyenDiRepository chuyenDiRepo, AuditService audit,
                          @Value("${app.retention.years:10}") int retentionYears) {
        this.canHoRepo = canHoRepo;
        this.cuTruRepo = cuTruRepo;
        this.cuDanRepo = cuDanRepo;
        this.xeRepo = xeRepo;
        this.hoaDonRepo = hoaDonRepo;
        this.thanhToanRepo = thanhToanRepo;
        this.phanAnhRepo = phanAnhRepo;
        this.taiKhoanRepo = taiKhoanRepo;
        this.yeuCauXeRepo = yeuCauXeRepo;
        this.chuyenDiRepo = chuyenDiRepo;
        this.audit = audit;
        this.retentionYears = retentionYears;
    }

    private CanHo apartment(Long id) {
        return canHoRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ #" + id));
    }

    private static BigDecimal outstanding(HoaDon h) {
        return h.getTongTien().subtract(h.getDaThanhToan()).max(BigDecimal.ZERO);
    }

    private List<HoaDon> unpaidInvoices(Long canHoId) {
        return hoaDonRepo.search(null, null, canHoId).stream()
                .filter(h -> h.getTrangThai() != HoaDon.TrangThai.DA_NOP && outstanding(h).signum() > 0).toList();
    }

    private static String headName(List<CuTru> active, Optional<TaiKhoan> account) {
        return active.stream().filter(CuTru::isLaChuHo).map(t -> t.getCuDan().getHoTen()).findFirst()
                .or(() -> active.stream().map(t -> t.getCuDan().getHoTen()).findFirst())
                .orElseGet(() -> account.map(TaiKhoan::getHoTen).orElse(null));
    }

    /** Danh sách kiểm tra trước khi chuyển đi / the checklist shown before confirming a move-out. */
    @Transactional(readOnly = true)
    public MoveOutCheck check(Long canHoId) {
        CanHo c = apartment(canHoId);
        List<CuTru> active = cuTruRepo.findActiveByCanHo(canHoId);
        Optional<TaiKhoan> acc = taiKhoanRepo.findByCanHoId(canHoId);
        int vehicles = (int) xeRepo.countByCanHoIdAndDenNgayIsNull(canHoId);
        int pending = (int) yeuCauXeRepo.countByCanHoIdAndTrangThai(canHoId, YeuCauXe.TrangThai.CHO_DUYET);
        List<HoaDon> debts = unpaidInvoices(canHoId);
        BigDecimal total = debts.stream().map(MoveOutService::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<HoaDonNo> rows = debts.stream().map(h -> new HoaDonNo(h.getId(), h.getMaHoaDon(), h.getDotThu().getTen(),
                h.getTongTien(), h.getDaThanhToan(), outstanding(h))).toList();
        boolean nothing = active.isEmpty() && vehicles == 0 && acc.isEmpty();
        return new MoveOutCheck(canHoId, c.getSoCan(), headName(active, acc), active.size(), vehicles, pending,
                acc.isPresent(), acc.map(TaiKhoan::getTenDangNhap).orElse(null), debts.size(), total, rows,
                !nothing, nothing ? "Căn hộ chưa có cư dân, phương tiện hay tài khoản nào để kết thúc" : null);
    }

    @Transactional
    public ChuyenDiRes moveOut(Long canHoId, MoveOutRequest r, AppUser actor) {
        CanHo c = apartment(canHoId);
        List<CuTru> active = cuTruRepo.findActiveByCanHo(canHoId);
        Optional<TaiKhoan> acc = taiKhoanRepo.findByCanHoId(canHoId);
        List<DangKyXe> vehicles = xeRepo.search(canHoId, true);
        if (active.isEmpty() && vehicles.isEmpty() && acc.isEmpty()) {
            throw ApiException.conflict("Căn " + c.getSoCan() + " chưa có cư dân, phương tiện hay tài khoản nào để kết thúc");
        }
        LocalDate today = LocalDate.now();
        LocalDate date = r.ngayChuyenDi() == null ? today : r.ngayChuyenDi();
        if (date.isAfter(today)) {
            throw ApiException.badRequest("Ngày chuyển đi không được ở tương lai");
        }
        for (CuTru t : active) {
            if (date.isBefore(t.getTuNgay())) {
                throw ApiException.badRequest("Ngày chuyển đi (" + date.format(DMY) + ") trước ngày bắt đầu cư trú của "
                        + t.getCuDan().getHoTen() + " (" + t.getTuNgay().format(DMY) + ")");
            }
        }
        // 1) Công nợ / debt gate
        List<HoaDon> debts = unpaidInvoices(canHoId);
        BigDecimal debt = debts.stream().map(MoveOutService::outstanding).reduce(BigDecimal.ZERO, BigDecimal::add);
        String note = r.ghiChuNo() == null ? "" : r.ghiChuNo().trim();
        if (debt.signum() > 0 && (!r.baoLuuNo() || note.length() < 5)) {
            throw ApiException.conflict("Căn " + c.getSoCan() + " còn nợ " + debt.stripTrailingZeros().toPlainString()
                    + " đ (" + debts.size() + " hóa đơn chưa thanh toán đủ). Hãy thu đủ hoặc xác nhận bảo lưu công nợ kèm ghi chú (tối thiểu 5 ký tự)");
        }
        String head = headName(active, acc);

        // 2) Giữ chứng từ gắn với căn hộ kèm tên chủ hộ tại thời điểm đó / keep vouchers with a head-name snapshot
        if (head != null) {
            hoaDonRepo.snapshotHeadName(canHoId, head);
        }
        // 3) Kết thúc cư trú, xe, yêu cầu xe đang chờ / end residencies, vehicles, pending requests
        Set<Long> cuDanIds = new LinkedHashSet<>();
        for (CuTru t : active) {
            t.setDenNgay(date);
            cuDanIds.add(t.getCuDan().getId());
        }
        for (DangKyXe x : vehicles) {
            x.setDenNgay(date.isBefore(x.getTuNgay()) ? x.getTuNgay() : date);
        }
        List<YeuCauXe> pending = yeuCauXeRepo.findByCanHoAndTrangThai(canHoId, YeuCauXe.TrangThai.CHO_DUYET);
        for (YeuCauXe y : pending) {
            y.setTrangThai(YeuCauXe.TrangThai.TU_CHOI);
            y.setLyDoTuChoi("Căn hộ đã chuyển đi");
            y.setNguoiDuyetId(actor.id());
            y.setNguoiDuyet(actor.username());
            y.setNgayDuyet(LocalDateTime.now(ZoneOffset.UTC));
        }
        // 4) Thu hồi tài khoản đăng nhập (giữ phản ánh / ghi nhận thu qua ảnh chụp tên)
        String username = null;
        if (acc.isPresent()) {
            TaiKhoan t = acc.get();
            username = t.getTenDangNhap();
            phanAnhRepo.detachAccount(t.getId());
            thanhToanRepo.detachRecorder(t.getId());
            taiKhoanRepo.delete(t);
            taiKhoanRepo.flush();
        }
        c.setTrangThai(CanHo.TrangThai.TRONG);

        ChuyenDi cd = new ChuyenDi();
        cd.setCanHo(c);
        cd.setSoCan(c.getSoCan());
        cd.setTenChuHo(head);
        cd.setNgayChuyenDi(date);
        cd.setNoConLai(debt);
        cd.setSoHoaDonNo(debts.size());
        cd.setXacNhanNo(debt.signum() > 0 ? ChuyenDi.XacNhanNo.BAO_LUU_NO : ChuyenDi.XacNhanNo.KHONG_NO);
        cd.setGhiChuNo(debt.signum() > 0 ? note : null);
        cd.setSoCuTruKetThuc(active.size());
        cd.setSoXeKetThuc(vehicles.size());
        cd.setSoYeuCauXeHuy(pending.size());
        cd.setTaiKhoanDaXoa(username);
        cd.setNguoiThucHienId(actor.id());
        cd.setNguoiThucHien(actor.username());
        cd.setHanLuuTru(date.plusYears(retentionYears));
        cd.getCuDanIds().addAll(cuDanIds);
        cd = chuyenDiRepo.save(cd);
        audit.record("CHUYEN_DI", "CAN_HO", canHoId, c, "Chuyển đi " + date.format(DMY) + "; chủ hộ: " + head
                + "; kết thúc " + active.size() + " cư trú, " + vehicles.size() + " xe, từ chối " + pending.size()
                + " yêu cầu xe; xóa tài khoản: " + (username == null ? "không có" : username)
                + "; nợ: " + debt.stripTrailingZeros().toPlainString() + " đ (" + cd.getXacNhanNo() + ")", actor.id());
        return ChuyenDiRes.of(cd);
    }

    @Transactional(readOnly = true)
    public List<ChuyenDiRes> list(Long canHoId) {
        return chuyenDiRepo.search(canHoId).stream().map(ChuyenDiRes::of).toList();
    }

    /**
     * Ẩn danh dữ liệu cá nhân của hộ đã chuyển đi. HET_THOI_HAN_LUU_TRU: chỉ khi đã qua hạn lưu trữ, ẩn cả tên chủ hộ
     * trên chứng từ. YEU_CAU_NGHI_DINH_13: làm ngay khi có yêu cầu hợp lệ (cần ghi chú), nhưng giữ tên chủ hộ trên
     * hóa đơn / thanh toán vì pháp luật kế toán bắt buộc lưu chứng từ.
     */
    @Transactional
    public ChuyenDiRes anonymise(Long id, AnDanhRequest r, AppUser actor) {
        ChuyenDi cd = chuyenDiRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy hồ sơ chuyển đi #" + id));
        if (cd.isDaAnDanh()) {
            throw ApiException.conflict("Hồ sơ chuyển đi này đã được ẩn danh");
        }
        String note = r.ghiChu() == null ? "" : r.ghiChu().trim();
        boolean expiry = r.lyDo() == ChuyenDi.LyDoAnDanh.HET_THOI_HAN_LUU_TRU;
        if (expiry && LocalDate.now().isBefore(cd.getHanLuuTru())) {
            throw ApiException.conflict("Chưa hết thời hạn lưu trữ chứng từ (đến " + cd.getHanLuuTru().format(DMY)
                    + "). Chỉ có thể ẩn danh sớm hơn khi có yêu cầu xóa dữ liệu theo Nghị định 13/2023");
        }
        if (!expiry && note.length() < 5) {
            throw ApiException.badRequest("Cần ghi chú thông tin yêu cầu xóa dữ liệu (người yêu cầu, ngày nhận, hình thức) — tối thiểu 5 ký tự");
        }
        int scrubbed = 0;
        int skipped = 0;
        for (Long cuDanId : new ArrayList<>(cd.getCuDanIds())) {
            Optional<CuDan> opt = cuDanRepo.findById(cuDanId);
            if (opt.isEmpty()) continue;
            if (!cuTruRepo.findActiveByCuDan(cuDanId).isEmpty()) {
                skipped++; // đang cư trú nơi khác: không đụng tới / still living elsewhere
                continue;
            }
            CuDan d = opt.get();
            d.setHoTen(ANON_PERSON + " #" + d.getId());
            d.setNgaySinh(null);
            d.setGioiTinh(null);
            d.setCccd(null);
            d.setSoDienThoai(null);
            d.setEmail(null);
            d.setNgheNghiep(null);
            d.setQueQuan(null);
            scrubbed++;
        }
        cuDanRepo.flush();
        phanAnhRepo.anonymiseSender(cd.getCanHo().getId(), cd.getCreatedAt(), ANON_PERSON);
        if (expiry) {
            hoaDonRepo.anonymiseHeadName(cd.getCanHo().getId(), cd.getCreatedAt(), ANON_HEAD);
            thanhToanRepo.anonymisePayer(cd.getCanHo().getId(), cd.getCreatedAt(), ANON_HEAD);
            cd.setTenChuHo(ANON_HEAD);
        }
        cd.setDaAnDanh(true);
        cd.setNgayAnDanh(LocalDateTime.now(ZoneOffset.UTC));
        cd.setLyDoAnDanh(r.lyDo());
        cd.setGhiChuAnDanh(note.isEmpty() ? null : note);
        audit.record("AN_DANH", "CHUYEN_DI", cd.getId(), cd.getCanHo(), "Ẩn danh " + scrubbed + " cư dân (bỏ qua " + skipped
                + " người đang cư trú nơi khác); lý do: " + r.lyDo() + (note.isEmpty() ? "" : "; ghi chú: " + note), actor.id());
        return ChuyenDiRes.of(cd);
    }
}
