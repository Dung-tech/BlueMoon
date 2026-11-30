package com.bluemoon;

import com.bluemoon.domain.*;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.*;
import com.bluemoon.service.BillingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Kiểm thử nghiệp vụ thu phí (tạo khoản thu, lập hóa đơn, thu phí) / Billing service tests.
 * Mỗi test rollback / each test rolls back.
 */
@SpringBootTest
@Transactional
class BillingServiceTest {
    @Autowired
    BillingService billing;
    @Autowired
    HoaDonRepository hoaDonRepo;
    @Autowired
    CanHoRepository canHoRepo;
    @Autowired
    TaiKhoanRepository taiKhoanRepo;

    private Long adminId() {
        return taiKhoanRepo.findByTenDangNhap("admin").orElseThrow().getId();
    }

    private HoaDon unpaidInvoice() {
        return hoaDonRepo.search(null, HoaDon.TrangThai.CHUA_NOP, null).stream()
                .filter(h -> h.getTongTien().compareTo(BigDecimal.valueOf(1000)) > 0)
                .findFirst().orElseThrow();
    }

    @Test
    void partialThenFullPaymentUpdatesStatus() {
        HoaDon h = unpaidInvoice();
        BigDecimal half = h.getTongTien().divide(BigDecimal.valueOf(2));
        ThanhToanRes r1 = billing.recordPayment(new ThanhToanRequest(h.getId(), half, ThanhToan.PhuongThuc.TIEN_MAT, null, "Test", null), adminId());
        assertThat(r1.trangThaiHoaDon()).isEqualTo(HoaDon.TrangThai.NOP_MOT_PHAN);
        BigDecimal rest = h.getTongTien().subtract(half);
        ThanhToanRes r2 = billing.recordPayment(new ThanhToanRequest(h.getId(), rest, ThanhToan.PhuongThuc.CHUYEN_KHOAN, "GD-TEST-001", "Test", null), adminId());
        assertThat(r2.trangThaiHoaDon()).isEqualTo(HoaDon.TrangThai.DA_NOP);
        assertThat(billing.invoiceDetail(h.getId()).conNo()).isEqualByComparingTo("0");
    }

    @Test
    void overpaymentIsRejected() {
        HoaDon h = unpaidInvoice();
        assertThatThrownBy(() -> billing.recordPayment(new ThanhToanRequest(h.getId(), h.getTongTien().add(BigDecimal.ONE),
                ThanhToan.PhuongThuc.TIEN_MAT, null, null, null), adminId()))
                .isInstanceOf(ApiException.class).hasMessageContaining("vượt quá");
    }

    @Test
    void duplicateTransactionCodeIsRejected() {
        HoaDon h = unpaidInvoice();
        billing.recordPayment(new ThanhToanRequest(h.getId(), BigDecimal.valueOf(1000), ThanhToan.PhuongThuc.QR, "GD-DUP", null, null), adminId());
        assertThatThrownBy(() -> billing.recordPayment(new ThanhToanRequest(h.getId(), BigDecimal.valueOf(1000),
                ThanhToan.PhuongThuc.QR, "GD-DUP", null, null), adminId()))
                .isInstanceOf(ApiException.class).hasMessageContaining("Mã giao dịch");
    }

    @Test
    void generateInvoicesForNewPeriodIsIdempotentAndUsesBriefPrices() {
        DotThuRes dot = billing.createPeriod(new DotThuRequest("T12-2026", "Phí tháng 12/2026", DotThu.Loai.HANG_THANG,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), LocalDate.of(2027, 1, 10), null));
        GenerateResult first = billing.generateInvoices(dot.id());
        long occupied = canHoRepo.findByTrangThaiNotOrderByTangAscSoCanAsc(CanHo.TrangThai.TRONG).size();
        assertThat(first.soHoaDonTao()).isEqualTo((int) occupied);
        GenerateResult second = billing.generateInvoices(dot.id());
        assertThat(second.soHoaDonTao()).isZero();
        assertThat(second.soBoQua()).isEqualTo((int) occupied);

        // Căn 1205: 62 m², 2 xe máy, 1 ô tô -> 62*5000 + 62*7000 + 2*70000 + 1*1200000
        Long canHo1205 = canHoRepo.findBySoCan("1205").orElseThrow().getId();
        HoaDonRes h = billing.listInvoices(dot.id(), null, canHo1205).get(0);
        assertThat(h.tongTien()).isEqualByComparingTo(BigDecimal.valueOf(62 * 5000 + 62 * 7000 + 2 * 70000 + 1_200_000));
        assertThat(h.trangThai()).isEqualTo(HoaDon.TrangThai.CHUA_NOP);
    }

    @Test
    void closedPeriodCannotGenerate() {
        DotThuRes dot = billing.createPeriod(new DotThuRequest("CLOSED-1", "Đợt đã đóng", DotThu.Loai.HANG_THANG,
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31), LocalDate.of(2025, 2, 10), DotThu.TrangThai.DONG));
        assertThatThrownBy(() -> billing.generateInvoices(dot.id())).isInstanceOf(ApiException.class);
    }

    @Test
    void voluntaryFeeCannotBeMandatory() {
        assertThatThrownBy(() -> billing.createFee(new KhoanThuRequest("DG_X", "Ủng hộ biển đảo", KhoanThu.Loai.DONG_GOP,
                KhoanThu.CachTinh.TU_NGUYEN, BigDecimal.TEN, "đ", true, true, null)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void utilityReadingAmountIsComputedFromUnitPrice() {
        Long canHo = canHoRepo.findBySoCan("1205").orElseThrow().getId();
        DotThuRes dot = billing.createPeriod(new DotThuRequest("T01-2027", "Phí tháng 01/2027", DotThu.Loai.HANG_THANG,
                LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 10), null));
        ChiSoRes r = billing.createReading(new ChiSoRequest(canHo, dot.id(), ChiSoTienIch.Loai.DIEN,
                BigDecimal.valueOf(100), BigDecimal.valueOf(300), null, null, null));
        assertThat(r.soTien()).isEqualByComparingTo(BigDecimal.valueOf(200 * 3500));
        assertThatThrownBy(() -> billing.createReading(new ChiSoRequest(canHo, dot.id(), ChiSoTienIch.Loai.NUOC,
                BigDecimal.valueOf(50), BigDecimal.valueOf(10), null, null, null)))
                .isInstanceOf(ApiException.class);
    }
}
