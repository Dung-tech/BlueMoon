package com.bluemoon.service;

import com.bluemoon.domain.*;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Thu phí: khoản thu, đợt thu, chỉ số tiện ích, lập hóa đơn và ghi nhận thanh toán.
 * Billing: fee catalog, periods, utility readings, invoice generation and payments.
 */
@Service
public class BillingService {
    private final KhoanThuRepository khoanThuRepo;
    private final DotThuRepository dotThuRepo;
    private final HoaDonRepository hoaDonRepo;
    private final ThanhToanRepository thanhToanRepo;
    private final ChiSoTienIchRepository chiSoRepo;
    private final CanHoRepository canHoRepo;
    private final DangKyXeRepository xeRepo;
    private final TaiKhoanRepository taiKhoanRepo;

    public BillingService(KhoanThuRepository khoanThuRepo, DotThuRepository dotThuRepo, HoaDonRepository hoaDonRepo,
                          ThanhToanRepository thanhToanRepo, ChiSoTienIchRepository chiSoRepo,
                          CanHoRepository canHoRepo, DangKyXeRepository xeRepo, TaiKhoanRepository taiKhoanRepo) {
        this.khoanThuRepo = khoanThuRepo;
        this.dotThuRepo = dotThuRepo;
        this.hoaDonRepo = hoaDonRepo;
        this.thanhToanRepo = thanhToanRepo;
        this.chiSoRepo = chiSoRepo;
        this.canHoRepo = canHoRepo;
        this.xeRepo = xeRepo;
        this.taiKhoanRepo = taiKhoanRepo;
    }

    // ================= Khoản thu / Fee catalog =================

    @Transactional(readOnly = true)
    public List<KhoanThuRes> listFees() {
        return khoanThuRepo.findAllByOrderByIdAsc().stream().map(KhoanThuRes::of).toList();
    }

    @Transactional
    public KhoanThuRes createFee(KhoanThuRequest r) {
        if (khoanThuRepo.existsByMa(r.ma().trim())) {
            throw ApiException.conflict("Mã khoản thu " + r.ma() + " đã tồn tại");
        }
        KhoanThu k = new KhoanThu();
        applyFee(k, r);
        return KhoanThuRes.of(khoanThuRepo.save(k));
    }

    @Transactional
    public KhoanThuRes updateFee(Long id, KhoanThuRequest r) {
        KhoanThu k = getFee(id);
        khoanThuRepo.findByMa(r.ma().trim()).filter(o -> !o.getId().equals(id)).ifPresent(o -> {
            throw ApiException.conflict("Mã khoản thu " + r.ma() + " đã tồn tại");
        });
        applyFee(k, r);
        return KhoanThuRes.of(k);
    }

    @Transactional
    public void deleteFee(Long id) {
        khoanThuRepo.delete(getFee(id));
        khoanThuRepo.flush();
    }

    private KhoanThu getFee(Long id) {
        return khoanThuRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy khoản thu #" + id));
    }

    private void applyFee(KhoanThu k, KhoanThuRequest r) {
        if (r.loai() == KhoanThu.Loai.DONG_GOP && r.batBuoc()) {
            throw ApiException.badRequest("Khoản đóng góp tự nguyện không thể là bắt buộc");
        }
        k.setMa(r.ma().trim().toUpperCase());
        k.setTen(r.ten().trim());
        k.setLoai(r.loai());
        k.setCachTinh(r.cachTinh());
        k.setDonGia(r.donGia());
        k.setDonVi(r.donVi());
        k.setBatBuoc(r.batBuoc());
        k.setKichHoat(r.kichHoat() == null || r.kichHoat());
        k.setMoTa(r.moTa());
    }

    // ================= Đợt thu / Collection periods =================

    @Transactional(readOnly = true)
    public List<DotThuRes> listPeriods() {
        return dotThuRepo.findAllByOrderByTuNgayDescIdDesc().stream().map(DotThuRes::of).toList();
    }

    @Transactional
    public DotThuRes createPeriod(DotThuRequest r) {
        if (dotThuRepo.existsByMaDot(r.maDot().trim())) {
            throw ApiException.conflict("Mã đợt " + r.maDot() + " đã tồn tại");
        }
        DotThu d = new DotThu();
        applyPeriod(d, r);
        return DotThuRes.of(dotThuRepo.save(d));
    }

    @Transactional
    public DotThuRes updatePeriod(Long id, DotThuRequest r) {
        DotThu d = getPeriod(id);
        dotThuRepo.findByMaDot(r.maDot().trim()).filter(o -> !o.getId().equals(id)).ifPresent(o -> {
            throw ApiException.conflict("Mã đợt " + r.maDot() + " đã tồn tại");
        });
        applyPeriod(d, r);
        return DotThuRes.of(d);
    }

    @Transactional
    public void deletePeriod(Long id) {
        dotThuRepo.delete(getPeriod(id));
        dotThuRepo.flush();
    }

    public DotThu getPeriod(Long id) {
        return dotThuRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy đợt thu #" + id));
    }

    private void applyPeriod(DotThu d, DotThuRequest r) {
        if (r.denNgay().isBefore(r.tuNgay())) {
            throw ApiException.badRequest("Ngày kết thúc phải sau ngày bắt đầu");
        }
        d.setMaDot(r.maDot().trim().toUpperCase());
        d.setTen(r.ten().trim());
        d.setLoai(r.loai());
        d.setTuNgay(r.tuNgay());
        d.setDenNgay(r.denNgay());
        d.setHanNop(r.hanNop());
        d.setTrangThai(r.trangThai() == null ? DotThu.TrangThai.MO : r.trangThai());
    }

    // ================= Chỉ số tiện ích (V2) / Utility readings =================

    @Transactional(readOnly = true)
    public List<ChiSoRes> listReadings(Long dotThuId, Long canHoId) {
        return chiSoRepo.search(dotThuId, canHoId).stream().map(ChiSoRes::of).toList();
    }

    @Transactional
    public ChiSoRes createReading(ChiSoRequest r) {
        if (chiSoRepo.findByCanHoIdAndDotThuIdAndLoai(r.canHoId(), r.dotThuId(), r.loai()).isPresent()) {
            throw ApiException.conflict("Căn hộ đã có chỉ số " + r.loai() + " cho đợt này");
        }
        ChiSoTienIch c = new ChiSoTienIch();
        c.setCanHo(canHoRepo.findById(r.canHoId()).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ")));
        c.setDotThu(getPeriod(r.dotThuId()));
        c.setLoai(r.loai());
        applyReading(c, r);
        return ChiSoRes.of(chiSoRepo.save(c));
    }

    @Transactional
    public ChiSoRes updateReading(Long id, ChiSoRequest r) {
        ChiSoTienIch c = chiSoRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy chỉ số"));
        applyReading(c, r);
        return ChiSoRes.of(c);
    }

    @Transactional
    public void deleteReading(Long id) {
        chiSoRepo.deleteById(id);
    }

    /** Nếu không nhập số tiền thì tính = tiêu thụ x đơn giá / amount = usage x unit price when omitted. */
    private void applyReading(ChiSoTienIch c, ChiSoRequest r) {
        BigDecimal cu = r.chiSoCu() == null ? BigDecimal.ZERO : r.chiSoCu();
        BigDecimal moi = r.chiSoMoi() == null ? cu : r.chiSoMoi();
        if (moi.compareTo(cu) < 0) {
            throw ApiException.badRequest("Chỉ số mới phải lớn hơn hoặc bằng chỉ số cũ");
        }
        c.setChiSoCu(cu);
        c.setChiSoMoi(moi);
        c.setMaHoaDonNcc(r.maHoaDonNcc());
        c.setGhiChu(r.ghiChu());
        if (r.soTien() != null) {
            c.setSoTien(r.soTien());
        } else {
            c.setSoTien(tinhTienTienIch(c.getLoai(), moi.subtract(cu)));
        }
    }

    BigDecimal tinhTienTienIch(ChiSoTienIch.Loai loai, BigDecimal tieuThu) {
        KhoanThu k = feeForUtility(loai);
        BigDecimal qty = loai == ChiSoTienIch.Loai.INTERNET ? BigDecimal.ONE : tieuThu;
        return k == null ? BigDecimal.ZERO : qty.multiply(k.getDonGia()).setScale(2, RoundingMode.HALF_UP);
    }

    private KhoanThu feeForUtility(ChiSoTienIch.Loai loai) {
        KhoanThu.Loai feeType = switch (loai) {
            case DIEN -> KhoanThu.Loai.DIEN;
            case NUOC -> KhoanThu.Loai.NUOC;
            case INTERNET -> KhoanThu.Loai.INTERNET;
        };
        return khoanThuRepo.findByLoaiAndKichHoatTrue(feeType).stream().findFirst().orElse(null);
    }

    // ================= Hóa đơn / Invoices =================

    @Transactional(readOnly = true)
    public List<HoaDonRes> listInvoices(Long dotThuId, HoaDon.TrangThai trangThai, Long canHoId) {
        return hoaDonRepo.search(dotThuId, trangThai, canHoId).stream().map(h -> HoaDonRes.of(h, false)).toList();
    }

    @Transactional(readOnly = true)
    public List<HoaDonRes> listInvoicesWithLines(Long canHoId) {
        return hoaDonRepo.search(null, null, canHoId).stream().map(h -> HoaDonRes.of(h, true)).toList();
    }

    @Transactional(readOnly = true)
    public HoaDonRes invoiceDetail(Long id) {
        return HoaDonRes.of(getInvoice(id), true);
    }

    public HoaDon getInvoice(Long id) {
        return hoaDonRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy hóa đơn #" + id));
    }

    @Transactional
    public void deleteInvoice(Long id) {
        HoaDon h = getInvoice(id);
        if (h.getDaThanhToan().signum() > 0) {
            throw ApiException.conflict("Hóa đơn đã có thanh toán, không thể xóa");
        }
        hoaDonRepo.delete(h);
    }

    /**
     * Lập hóa đơn hàng loạt cho mọi căn đang sử dụng trong một đợt (bỏ qua căn đã có hóa đơn).
     * Batch-generate invoices for every occupied unit in a period (skips existing ones).
     */
    @Transactional
    public GenerateResult generateInvoices(Long dotThuId) {
        DotThu dot = getPeriod(dotThuId);
        if (dot.getTrangThai() == DotThu.TrangThai.DONG) {
            throw ApiException.badRequest("Đợt thu đã đóng, không thể lập thêm hóa đơn");
        }
        List<KhoanThu> fees = khoanThuRepo.findAllByOrderByIdAsc().stream().filter(KhoanThu::isKichHoat).toList();
        int created = 0;
        int skipped = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (CanHo c : canHoRepo.findByTrangThaiNotOrderByTangAscSoCanAsc(CanHo.TrangThai.TRONG)) {
            if (hoaDonRepo.existsByCanHoIdAndDotThuId(c.getId(), dot.getId())) {
                skipped++;
                continue;
            }
            HoaDon h = buildInvoice(c, dot, fees);
            if (h.getChiTiet().isEmpty()) {
                skipped++;
                continue;
            }
            hoaDonRepo.save(h);
            created++;
            total = total.add(h.getTongTien());
        }
        return new GenerateResult(dot.getId(), created, skipped, total);
    }

    HoaDon buildInvoice(CanHo c, DotThu dot, List<KhoanThu> fees) {
        HoaDon h = new HoaDon();
        h.setMaHoaDon("HD-" + dot.getMaDot() + "-" + c.getSoCan());
        h.setCanHo(c);
        h.setDotThu(dot);
        h.setHanNop(dot.getHanNop());
        if (dot.getLoai() == DotThu.Loai.HANG_THANG) {
            for (KhoanThu k : fees) {
                if (!k.isBatBuoc()) continue;
                switch (k.getCachTinh()) {
                    case THEO_M2 -> addLine(h, k, null, c.getDienTich(), k.getDonGia(),
                            "Diện tích " + c.getDienTich().stripTrailingZeros().toPlainString() + " m²");
                    case THEO_XE -> {
                        DangKyXe.LoaiXe loaiXe = k.getMa().contains("O_TO") ? DangKyXe.LoaiXe.O_TO : DangKyXe.LoaiXe.XE_MAY;
                        long n = xeRepo.countByCanHoIdAndLoaiXeAndDenNgayIsNull(c.getId(), loaiXe);
                        if (n > 0) addLine(h, k, null, BigDecimal.valueOf(n), k.getDonGia(), n + " xe");
                    }
                    case CO_DINH -> addLine(h, k, null, BigDecimal.ONE, k.getDonGia(), null);
                    default -> { /* THEO_CHI_SO lấy từ chi_so_tien_ich bên dưới */ }
                }
            }
            for (ChiSoTienIch cs : chiSoRepo.findByCanHoIdAndDotThuId(c.getId(), dot.getId())) {
                KhoanThu k = feeForUtility(cs.getLoai());
                if (k == null || cs.getSoTien().signum() == 0) continue;
                BigDecimal qty = cs.getTieuThu().signum() > 0 ? cs.getTieuThu() : BigDecimal.ONE;
                BigDecimal unit = cs.getSoTien().divide(qty, 2, RoundingMode.HALF_UP);
                ChiTietHoaDon line = addLine(h, k, cs, qty, unit,
                        cs.getMaHoaDonNcc() == null ? null : "HĐ NCC " + cs.getMaHoaDonNcc());
                line.setThanhTien(cs.getSoTien());
            }
        } else {
            for (KhoanThu k : fees) {
                if (k.getLoai() == KhoanThu.Loai.DONG_GOP) {
                    addLine(h, k, null, BigDecimal.ONE, k.getDonGia(), "Mức đóng góp gợi ý (tự nguyện)");
                }
            }
        }
        h.setTongTien(h.getChiTiet().stream().map(ChiTietHoaDon::getThanhTien).reduce(BigDecimal.ZERO, BigDecimal::add));
        h.capNhatTrangThai();
        return h;
    }

    private ChiTietHoaDon addLine(HoaDon h, KhoanThu k, ChiSoTienIch cs, BigDecimal qty, BigDecimal unit, String moTa) {
        ChiTietHoaDon line = new ChiTietHoaDon();
        line.setHoaDon(h);
        line.setKhoanThu(k);
        line.setChiSo(cs);
        line.setSoLuong(qty);
        line.setDonGia(unit);
        line.setThanhTien(qty.multiply(unit).setScale(2, RoundingMode.HALF_UP));
        line.setMoTa(moTa);
        h.getChiTiet().add(line);
        return line;
    }

    // ================= Thanh toán / Payments =================

    @Transactional(readOnly = true)
    public List<ThanhToanRes> listPayments(Long hoaDonId, Long canHoId) {
        return thanhToanRepo.search(hoaDonId, canHoId).stream().map(ThanhToanRes::of).toList();
    }

    /**
     * Ghi nhận thanh toán và cập nhật trạng thái hóa đơn trong cùng giao dịch.
     * Record a payment and update invoice status (CHUA_NOP / NOP_MOT_PHAN / DA_NOP) atomically.
     */
    @Transactional
    public ThanhToanRes recordPayment(ThanhToanRequest r, Long nguoiGhiNhanId) {
        HoaDon h = getInvoice(r.hoaDonId());
        if (h.getTrangThai() == HoaDon.TrangThai.DA_NOP) {
            throw ApiException.conflict("Hóa đơn đã được thanh toán đủ");
        }
        if (r.soTien().compareTo(h.getConNo()) > 0) {
            throw ApiException.badRequest("Số tiền vượt quá số còn nợ (" + h.getConNo().toPlainString() + ")");
        }
        String maGd = r.maGiaoDich() == null || r.maGiaoDich().isBlank() ? null : r.maGiaoDich().trim();
        if (maGd != null && thanhToanRepo.existsByMaGiaoDich(maGd)) {
            throw ApiException.conflict("Mã giao dịch đã tồn tại");
        }
        ThanhToan t = new ThanhToan();
        t.setHoaDon(h);
        t.setSoTien(r.soTien());
        t.setPhuongThuc(r.phuongThuc());
        t.setMaGiaoDich(maGd);
        t.setNguoiNop(r.nguoiNop());
        t.setGhiChu(r.ghiChu());
        t.setThoiDiem(LocalDateTime.now(ZoneOffset.UTC));
        if (nguoiGhiNhanId != null) {
            taiKhoanRepo.findById(nguoiGhiNhanId).ifPresent(t::setNguoiGhiNhan);
        }
        h.setDaThanhToan(h.getDaThanhToan().add(r.soTien()));
        h.capNhatTrangThai();
        return ThanhToanRes.of(thanhToanRepo.save(t));
    }
}
