package com.bluemoon.dto;

import com.bluemoon.domain.*;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Các DTO yêu cầu (đầu vào API) / Request DTOs (API input).
 */
public final class Requests {
    private Requests() {
    }

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {
    }

    public record ChangePasswordRequest(@NotBlank String currentPassword,
                                        @NotBlank @Size(min = 8, max = 100, message = "tối thiểu 8 ký tự") String newPassword) {
    }

    public record CanHoRequest(@NotBlank @Size(max = 20) String soCan,
                               @NotNull @Min(1) @Max(30) Integer tang,
                               @NotNull @DecimalMin(value = "1.0") BigDecimal dienTich,
                               @NotNull CanHo.LoaiCan loaiCan,
                               @NotNull CanHo.TrangThai trangThai,
                               @Size(max = 255) String ghiChu) {
    }

    public record CuDanRequest(@NotBlank @Size(max = 100) String hoTen,
                               LocalDate ngaySinh,
                               CuDan.GioiTinh gioiTinh,
                               @Size(max = 20) String cccd,
                               @Size(max = 20) String soDienThoai,
                               @Email @Size(max = 120) String email,
                               @Size(max = 100) String ngheNghiep,
                               @Size(max = 150) String queQuan) {
    }

    public record CuTruRequest(@NotNull Long cuDanId,
                               @NotNull Long canHoId,
                               boolean laChuHo,
                               @NotNull CuTru.QuanHe quanHeChuHo,
                               @NotNull CuTru.LoaiCuTru loaiCuTru,
                               @NotNull LocalDate tuNgay,
                               LocalDate denNgay,
                               @Size(max = 255) String ghiChu) {
    }

    public record EndRequest(LocalDate denNgay) {
    }

    public record KhoanThuRequest(@NotBlank @Size(max = 30) String ma,
                                  @NotBlank @Size(max = 150) String ten,
                                  @NotNull KhoanThu.Loai loai,
                                  @NotNull KhoanThu.CachTinh cachTinh,
                                  @NotNull @DecimalMin("0") BigDecimal donGia,
                                  @NotBlank @Size(max = 30) String donVi,
                                  boolean batBuoc,
                                  Boolean kichHoat,
                                  @Size(max = 500) String moTa) {
    }

    public record DotThuRequest(@NotBlank @Size(max = 30) String maDot,
                                @NotBlank @Size(max = 150) String ten,
                                @NotNull DotThu.Loai loai,
                                @NotNull LocalDate tuNgay,
                                @NotNull LocalDate denNgay,
                                @NotNull LocalDate hanNop,
                                DotThu.TrangThai trangThai) {
    }

    public record GenerateInvoicesRequest(@NotNull Long dotThuId) {
    }

    public record ThanhToanRequest(@NotNull Long hoaDonId,
                                   @NotNull @DecimalMin(value = "0.01") BigDecimal soTien,
                                   @NotNull ThanhToan.PhuongThuc phuongThuc,
                                   @Size(max = 60) String maGiaoDich,
                                   @Size(max = 100) String nguoiNop,
                                   @Size(max = 255) String ghiChu) {
    }

    public record DangKyXeRequest(@NotNull Long canHoId,
                                  Long cuDanId,
                                  @NotBlank @Size(max = 20) String bienSo,
                                  @NotNull DangKyXe.LoaiXe loaiXe,
                                  @Size(max = 60) String hangXe,
                                  @Size(max = 30) String mauXe,
                                  LocalDate tuNgay) {
    }

    public record ChiSoRequest(@NotNull Long canHoId,
                               @NotNull Long dotThuId,
                               @NotNull ChiSoTienIch.Loai loai,
                               @DecimalMin("0") BigDecimal chiSoCu,
                               @DecimalMin("0") BigDecimal chiSoMoi,
                               @DecimalMin("0") BigDecimal soTien,
                               @Size(max = 50) String maHoaDonNcc,
                               @Size(max = 255) String ghiChu) {
    }

    public record ThongBaoRequest(@NotBlank @Size(max = 200) String tieuDe,
                                  @NotBlank @Size(max = 4000) String noiDung,
                                  @NotNull ThongBao.Loai loai,
                                  Long canHoId) {
    }

    /**
     * Phản ánh có cấu trúc. Mọi trường là chuỗi để máy chủ tự kiểm tra và trả lỗi từng trường (HTTP 422) bằng tiếng Việt.
     * Structured feedback; fields are strings so the server can return per-field Vietnamese errors (HTTP 422).
     */
    public record PhanAnhRequest(String danhMuc, String viTri, String tieuDe, String noiDung, String ngayXayRa) {
    }

    public record PhanAnhUpdateRequest(@NotNull PhanAnh.TrangThai trangThai,
                                       @Size(max = 4000) String phanHoi) {
    }

    /** Cấp tài khoản theo căn hộ: tên đăng nhập = số căn, mật khẩu do hệ thống sinh / account grant per apartment. */
    public record CapTaiKhoanRequest(@NotNull Long canHoId) {
    }

    public record NoiQuyRequest(@NotBlank @Size(max = 200) String tieuDe,
                                @NotBlank @Size(max = 4000) String noiDung,
                                Integer thuTu, Boolean hieuLuc) {
    }

    /** Chuyển đi: ngày chuyển đi, xác nhận bảo lưu công nợ nếu còn nợ / move-out request. */
    public record MoveOutRequest(LocalDate ngayChuyenDi, boolean baoLuuNo, @Size(max = 500) String ghiChuNo) {
    }

    /** Ẩn danh hóa dữ liệu cá nhân sau chuyển đi / anonymise personal data after a move-out. */
    public record AnDanhRequest(@NotNull ChuyenDi.LyDoAnDanh lyDo, @Size(max = 500) String ghiChu) {
    }

    /** Quyết định của Ban quản trị với yêu cầu xe (lý do bắt buộc khi từ chối) / BQL decision on a vehicle request. */
    public record QuyetDinhYeuCauXe(@Size(max = 500) String lyDo) {
    }

    /** Đóng góp quỹ (thanh toán giả lập) / fund contribution (simulated payment). */
    public record DongGopRequest(@NotNull BigDecimal soTien, @NotNull ThanhToan.PhuongThuc phuongThuc) {
    }
}
