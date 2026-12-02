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

/** Hóa đơn theo căn hộ và đợt thu / Invoice per apartment per period. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "hoa_don")
public class HoaDon extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_hoa_don", nullable = false, length = 40)
    private String maHoaDon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "can_ho_id", nullable = false)
    private CanHo canHo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dot_thu_id", nullable = false)
    private DotThu dotThu;

    /** Tên chủ hộ tại thời điểm phát sinh / chuyển đi (chứng từ kế toán) / head-of-household name snapshot. */
    @Column(name = "ten_chu_ho", length = 100)
    private String tenChuHo;

    @Column(name = "tong_tien", nullable = false, precision = 15, scale = 2)
    private BigDecimal tongTien = BigDecimal.ZERO;

    @Column(name = "da_thanh_toan", nullable = false, precision = 15, scale = 2)
    private BigDecimal daThanhToan = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "trang_thai", nullable = false, length = 20)
    private TrangThai trangThai = TrangThai.CHUA_NOP;

    @Column(name = "han_nop", nullable = false)
    private LocalDate hanNop;

    @Column(name = "ghi_chu")
    private String ghiChu;

    @OneToMany(mappedBy = "hoaDon", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private java.util.List<ChiTietHoaDon> chiTiet = new java.util.ArrayList<>();

    public enum TrangThai { CHUA_NOP, NOP_MOT_PHAN, DA_NOP }

    /** Số tiền còn nợ / outstanding amount. */
    public BigDecimal getConNo() {
        return tongTien.subtract(daThanhToan).max(BigDecimal.ZERO);
    }

    /** Cập nhật trạng thái theo số đã thu / recompute status from paid amount. */
    public void capNhatTrangThai() {
        if (daThanhToan.signum() <= 0) {
            trangThai = TrangThai.CHUA_NOP;
        } else if (daThanhToan.compareTo(tongTien) >= 0) {
            trangThai = TrangThai.DA_NOP;
        } else {
            trangThai = TrangThai.NOP_MOT_PHAN;
        }
    }
}
