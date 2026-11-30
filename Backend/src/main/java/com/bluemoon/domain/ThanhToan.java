package com.bluemoon.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Một lần thanh toán cho hóa đơn / A payment against an invoice. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "thanh_toan")
public class ThanhToan extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hoa_don_id", nullable = false)
    private HoaDon hoaDon;

    @Column(name = "so_tien", nullable = false, precision = 15, scale = 2)
    private BigDecimal soTien;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "phuong_thuc", nullable = false, length = 20)
    private PhuongThuc phuongThuc;

    @Column(name = "ma_giao_dich", length = 60)
    private String maGiaoDich;

    @Column(name = "nguoi_nop", length = 100)
    private String nguoiNop;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nguoi_ghi_nhan_id")
    private TaiKhoan nguoiGhiNhan;

    @Column(name = "thoi_diem", nullable = false)
    private LocalDateTime thoiDiem;

    @Column(name = "ghi_chu")
    private String ghiChu;

    public enum PhuongThuc { TIEN_MAT, CHUYEN_KHOAN, QR }
}
