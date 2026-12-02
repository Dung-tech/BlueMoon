package com.bluemoon.dto;

import com.bluemoon.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Các DTO phản hồi (tránh lộ entity / vòng lặp JSON) / Response DTOs.
 */
public final class Responses {
    private Responses() {
    }

    public record UserInfo(Long id, String username, String hoTen, String role, Long cuDanId, Long canHoId,
                           String soCan, boolean mustChangePassword) {
        public static UserInfo of(TaiKhoan t) {
            return new UserInfo(t.getId(), t.getTenDangNhap(), t.getHoTen(), t.getVaiTro().name(),
                    t.getCuDan() == null ? null : t.getCuDan().getId(),
                    t.getCanHo() == null ? null : t.getCanHo().getId(),
                    t.getCanHo() == null ? null : t.getCanHo().getSoCan(), t.isMustChangePassword());
        }
    }

    public record LoginResponse(String token, String tokenType, long expiresIn, UserInfo user) {
    }

    public record CanHoRes(Long id, String soCan, Integer tang, BigDecimal dienTich, CanHo.LoaiCan loaiCan,
                           CanHo.TrangThai trangThai, String ghiChu) {
        public static CanHoRes of(CanHo c) {
            return new CanHoRes(c.getId(), c.getSoCan(), c.getTang(), c.getDienTich(), c.getLoaiCan(),
                    c.getTrangThai(), c.getGhiChu());
        }
    }

    public record CuDanRes(Long id, String hoTen, LocalDate ngaySinh, CuDan.GioiTinh gioiTinh, String cccd,
                           String soDienThoai, String email, String ngheNghiep, String queQuan) {
        public static CuDanRes of(CuDan d) {
            return new CuDanRes(d.getId(), d.getHoTen(), d.getNgaySinh(), d.getGioiTinh(), d.getCccd(),
                    d.getSoDienThoai(), d.getEmail(), d.getNgheNghiep(), d.getQueQuan());
        }
    }

    public record CuTruRes(Long id, Long cuDanId, String hoTen, Long canHoId, String soCan, boolean laChuHo,
                           CuTru.QuanHe quanHeChuHo, CuTru.LoaiCuTru loaiCuTru, LocalDate tuNgay,
                           LocalDate denNgay, String ghiChu) {
        public static CuTruRes of(CuTru t) {
            return new CuTruRes(t.getId(), t.getCuDan().getId(), t.getCuDan().getHoTen(), t.getCanHo().getId(),
                    t.getCanHo().getSoCan(), t.isLaChuHo(), t.getQuanHeChuHo(), t.getLoaiCuTru(), t.getTuNgay(),
                    t.getDenNgay(), t.getGhiChu());
        }
    }

    public record DangKyXeRes(Long id, Long canHoId, String soCan, Long cuDanId, String chuXe, String bienSo,
                              DangKyXe.LoaiXe loaiXe, String hangXe, String mauXe, LocalDate tuNgay,
                              LocalDate denNgay) {
        public static DangKyXeRes of(DangKyXe x) {
            return new DangKyXeRes(x.getId(), x.getCanHo().getId(), x.getCanHo().getSoCan(),
                    x.getCuDan() == null ? null : x.getCuDan().getId(),
                    x.getCuDan() == null ? null : x.getCuDan().getHoTen(),
                    x.getBienSo(), x.getLoaiXe(), x.getHangXe(), x.getMauXe(), x.getTuNgay(), x.getDenNgay());
        }
    }

    public record KhoanThuRes(Long id, String ma, String ten, KhoanThu.Loai loai, KhoanThu.CachTinh cachTinh,
                              BigDecimal donGia, String donVi, boolean batBuoc, boolean kichHoat, String moTa) {
        public static KhoanThuRes of(KhoanThu k) {
            return new KhoanThuRes(k.getId(), k.getMa(), k.getTen(), k.getLoai(), k.getCachTinh(), k.getDonGia(),
                    k.getDonVi(), k.isBatBuoc(), k.isKichHoat(), k.getMoTa());
        }
    }

    public record DotThuRes(Long id, String maDot, String ten, DotThu.Loai loai, LocalDate tuNgay,
                            LocalDate denNgay, LocalDate hanNop, DotThu.TrangThai trangThai) {
        public static DotThuRes of(DotThu d) {
            return new DotThuRes(d.getId(), d.getMaDot(), d.getTen(), d.getLoai(), d.getTuNgay(), d.getDenNgay(),
                    d.getHanNop(), d.getTrangThai());
        }
    }

    public record ChiTietRes(Long id, Long khoanThuId, String khoanThu, KhoanThu.Loai loai, String moTa, BigDecimal soLuong,
                             BigDecimal donGia, BigDecimal thanhTien) {
        public static ChiTietRes of(ChiTietHoaDon c) {
            return new ChiTietRes(c.getId(), c.getKhoanThu().getId(), c.getKhoanThu().getTen(), c.getKhoanThu().getLoai(), c.getMoTa(),
                    c.getSoLuong(), c.getDonGia(), c.getThanhTien());
        }
    }

    public record HoaDonRes(Long id, String maHoaDon, Long canHoId, String soCan, Long dotThuId, String dotThu,
                            BigDecimal tongTien, BigDecimal daThanhToan, BigDecimal conNo,
                            HoaDon.TrangThai trangThai, LocalDate hanNop, String ghiChu, List<ChiTietRes> chiTiet) {
        public static HoaDonRes of(HoaDon h, boolean withLines) {
            return new HoaDonRes(h.getId(), h.getMaHoaDon(), h.getCanHo().getId(), h.getCanHo().getSoCan(),
                    h.getDotThu().getId(), h.getDotThu().getTen(), h.getTongTien(), h.getDaThanhToan(),
                    h.getConNo(), h.getTrangThai(), h.getHanNop(), h.getGhiChu(),
                    withLines ? h.getChiTiet().stream().map(ChiTietRes::of).toList() : null);
        }
    }

    public record ThanhToanRes(Long id, Long hoaDonId, String maHoaDon, String soCan, String dotThu,
                               BigDecimal soTien, ThanhToan.PhuongThuc phuongThuc, String maGiaoDich,
                               String nguoiNop, String nguoiGhiNhan, LocalDateTime thoiDiem, String ghiChu,
                               HoaDon.TrangThai trangThaiHoaDon) {
        public static ThanhToanRes of(ThanhToan t) {
            HoaDon h = t.getHoaDon();
            return new ThanhToanRes(t.getId(), h.getId(), h.getMaHoaDon(), h.getCanHo().getSoCan(),
                    h.getDotThu().getTen(), t.getSoTien(), t.getPhuongThuc(), t.getMaGiaoDich(), t.getNguoiNop(),
                    t.getNguoiGhiNhan() == null ? null : t.getNguoiGhiNhan().getHoTen(), t.getThoiDiem(),
                    t.getGhiChu(), h.getTrangThai());
        }
    }

    public record ChiSoRes(Long id, Long canHoId, String soCan, Long dotThuId, String dotThu,
                           ChiSoTienIch.Loai loai, BigDecimal chiSoCu, BigDecimal chiSoMoi, BigDecimal tieuThu,
                           BigDecimal soTien, String maHoaDonNcc, String ghiChu) {
        public static ChiSoRes of(ChiSoTienIch c) {
            return new ChiSoRes(c.getId(), c.getCanHo().getId(), c.getCanHo().getSoCan(), c.getDotThu().getId(),
                    c.getDotThu().getTen(), c.getLoai(), c.getChiSoCu(), c.getChiSoMoi(), c.getTieuThu(),
                    c.getSoTien(), c.getMaHoaDonNcc(), c.getGhiChu());
        }
    }

    public record ThongBaoRes(Long id, String tieuDe, String noiDung, ThongBao.Loai loai, Long canHoId,
                              String soCan, String nguoiTao, LocalDateTime createdAt) {
        public static ThongBaoRes of(ThongBao t) {
            return new ThongBaoRes(t.getId(), t.getTieuDe(), t.getNoiDung(), t.getLoai(),
                    t.getCanHo() == null ? null : t.getCanHo().getId(),
                    t.getCanHo() == null ? null : t.getCanHo().getSoCan(),
                    t.getNguoiTao() == null ? null : t.getNguoiTao().getHoTen(), t.getCreatedAt());
        }
    }

    public record PhanAnhRes(Long id, String tieuDe, String noiDung, PhanAnh.DanhMuc danhMuc,
                             PhanAnh.TrangThai trangThai, String phanHoi, String soCan, String nguoiGui,
                             LocalDateTime createdAt, LocalDateTime updatedAt) {
        public static PhanAnhRes of(PhanAnh p) {
            return new PhanAnhRes(p.getId(), p.getTieuDe(), p.getNoiDung(), p.getDanhMuc(), p.getTrangThai(),
                    p.getPhanHoi(), p.getCanHo() == null ? null : p.getCanHo().getSoCan(),
                    p.getNguoiGui().getHoTen(), p.getCreatedAt(), p.getUpdatedAt());
        }
    }

    public record TaiKhoanRes(Long id, String tenDangNhap, String hoTen, String vaiTro, Long cuDanId,
                              boolean kichHoat, LocalDateTime lanDangNhapCuoi, Long canHoId, String soCan,
                              String chuHo, String cccdChuHo, boolean mustChangePassword) {
        /** chuHo: chủ hộ đang cư trú của căn hộ (có thể null) / current head of household (nullable). */
        public static TaiKhoanRes of(TaiKhoan t, CuDan chuHo) {
            return new TaiKhoanRes(t.getId(), t.getTenDangNhap(), t.getHoTen(), t.getVaiTro().name(),
                    t.getCuDan() == null ? null : t.getCuDan().getId(), t.isKichHoat(), t.getLanDangNhapCuoi(),
                    t.getCanHo() == null ? null : t.getCanHo().getId(),
                    t.getCanHo() == null ? null : t.getCanHo().getSoCan(),
                    chuHo == null ? null : chuHo.getHoTen(), chuHo == null ? null : chuHo.getCccd(), t.isMustChangePassword());
        }
    }

    /** Kết quả cấp tài khoản: mật khẩu tạm chỉ trả về một lần / account grant result: one-time temporary password. */
    public record CapTaiKhoanKetQua(TaiKhoanRes taiKhoan, String matKhauTamThoi) {
    }

    public record NoiQuyRes(Long id, String tieuDe, String noiDung, int thuTu, boolean hieuLuc) {
        public static NoiQuyRes of(NoiQuy n) {
            return new NoiQuyRes(n.getId(), n.getTieuDe(), n.getNoiDung(), n.getThuTu(), n.isHieuLuc());
        }
    }

    /** Quỹ đóng góp đang mở và phần đóng góp của căn hộ / an open fund with this apartment's contributions. */
    public record QuyRes(Long dotThuId, String maDot, String ten, java.time.LocalDate tuNgay, java.time.LocalDate denNgay,
                         java.math.BigDecimal mucToiThieu, java.math.BigDecimal mucGoiY, java.math.BigDecimal daDongGop,
                         long soLanDong) {
    }

    public record DongGopKetQua(ThanhToanRes thanhToan, QuyRes quy) {
    }

    public record CanHoDetail(CanHoRes canHo, List<CuTruRes> thanhVien, List<DangKyXeRes> phuongTien) {
    }

    public record GenerateResult(Long dotThuId, int soHoaDonTao, int soBoQua, BigDecimal tongTien) {
    }

    public record DotThuStat(Long dotThuId, String maDot, String ten, long soHoaDon, BigDecimal tongPhaiThu,
                             BigDecimal tongDaThu, long soHoDaNop) {
    }

    public record KhoanThuStat(String khoanThu, BigDecimal tongTien) {
    }

    public record Overview(long tongCanHo, long canHoDangO, long canHoChoThue, long canHoTrong,
                           long tongCuDan, long tamTru, long tamVang,
                           long xeMay, long oTo,
                           long tongHoaDon, long hoaDonChuaNop, long hoaDonNopMotPhan, long hoaDonDaNop,
                           BigDecimal tongPhaiThu, BigDecimal tongDaThu, BigDecimal tongConNo, double tyLeThu,
                           long phanAnhMoi, long phanAnhDangXuLy,
                           List<DotThuStat> theoDotThu, List<KhoanThuStat> theoKhoanThu) {
    }
}
