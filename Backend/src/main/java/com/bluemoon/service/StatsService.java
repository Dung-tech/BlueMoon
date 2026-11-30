package com.bluemoon.service;

import com.bluemoon.domain.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Thống kê tổng quan từ dữ liệu thật (luồng 4 của đề) / Real dashboard statistics.
 */
@Service
public class StatsService {
    private final CanHoRepository canHoRepo;
    private final CuTruRepository cuTruRepo;
    private final DangKyXeRepository xeRepo;
    private final HoaDonRepository hoaDonRepo;
    private final ChiTietHoaDonRepository chiTietRepo;
    private final PhanAnhRepository phanAnhRepo;

    public StatsService(CanHoRepository canHoRepo, CuTruRepository cuTruRepo, DangKyXeRepository xeRepo,
                        HoaDonRepository hoaDonRepo, ChiTietHoaDonRepository chiTietRepo, PhanAnhRepository phanAnhRepo) {
        this.canHoRepo = canHoRepo;
        this.cuTruRepo = cuTruRepo;
        this.xeRepo = xeRepo;
        this.hoaDonRepo = hoaDonRepo;
        this.chiTietRepo = chiTietRepo;
        this.phanAnhRepo = phanAnhRepo;
    }

    @Transactional(readOnly = true)
    public Overview overview() {
        BigDecimal phaiThu = hoaDonRepo.sumTongTien();
        BigDecimal daThu = hoaDonRepo.sumDaThanhToan();
        double tyLe = phaiThu.signum() == 0 ? 0.0
                : daThu.multiply(BigDecimal.valueOf(100)).divide(phaiThu, 2, RoundingMode.HALF_UP).doubleValue();
        List<DotThuStat> byPeriod = hoaDonRepo.statsByDotThu(HoaDon.TrangThai.DA_NOP).stream()
                .map(r -> new DotThuStat((Long) r[0], (String) r[1], (String) r[2], ((Number) r[3]).longValue(),
                        (BigDecimal) r[4], (BigDecimal) r[5], ((Number) r[6]).longValue()))
                .toList();
        List<KhoanThuStat> byFee = chiTietRepo.sumByKhoanThu().stream()
                .map(r -> new KhoanThuStat((String) r[0], (BigDecimal) r[1])).toList();
        return new Overview(
                canHoRepo.count(),
                canHoRepo.countByTrangThai(CanHo.TrangThai.DANG_O),
                canHoRepo.countByTrangThai(CanHo.TrangThai.CHO_THUE),
                canHoRepo.countByTrangThai(CanHo.TrangThai.TRONG),
                cuTruRepo.countActiveResidents(),
                cuTruRepo.countByLoaiCuTruAndDenNgayIsNull(CuTru.LoaiCuTru.TAM_TRU),
                cuTruRepo.countByLoaiCuTruAndDenNgayIsNull(CuTru.LoaiCuTru.TAM_VANG),
                xeRepo.countByLoaiXeAndDenNgayIsNull(DangKyXe.LoaiXe.XE_MAY),
                xeRepo.countByLoaiXeAndDenNgayIsNull(DangKyXe.LoaiXe.O_TO),
                hoaDonRepo.count(),
                hoaDonRepo.countByTrangThai(HoaDon.TrangThai.CHUA_NOP),
                hoaDonRepo.countByTrangThai(HoaDon.TrangThai.NOP_MOT_PHAN),
                hoaDonRepo.countByTrangThai(HoaDon.TrangThai.DA_NOP),
                phaiThu, daThu, phaiThu.subtract(daThu).max(BigDecimal.ZERO), tyLe,
                phanAnhRepo.countByTrangThai(PhanAnh.TrangThai.MOI),
                phanAnhRepo.countByTrangThai(PhanAnh.TrangThai.DANG_XU_LY),
                byPeriod, byFee);
    }
}
