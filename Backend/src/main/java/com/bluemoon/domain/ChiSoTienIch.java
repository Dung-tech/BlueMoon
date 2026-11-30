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

/** Chỉ số điện/nước/internet theo đợt (V2) / Utility meter reading. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "chi_so_tien_ich")
public class ChiSoTienIch extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "can_ho_id", nullable = false)
    private CanHo canHo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dot_thu_id", nullable = false)
    private DotThu dotThu;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Loai loai;

    @Column(name = "chi_so_cu", nullable = false, precision = 12, scale = 2)
    private BigDecimal chiSoCu = BigDecimal.ZERO;

    @Column(name = "chi_so_moi", nullable = false, precision = 12, scale = 2)
    private BigDecimal chiSoMoi = BigDecimal.ZERO;

    @Column(name = "so_tien", nullable = false, precision = 15, scale = 2)
    private BigDecimal soTien;

    @Column(name = "ma_hoa_don_ncc", length = 50)
    private String maHoaDonNcc;

    @Column(name = "ghi_chu")
    private String ghiChu;

    public enum Loai { DIEN, NUOC, INTERNET }

    /** Lượng tiêu thụ / consumption. */
    public BigDecimal getTieuThu() {
        return chiSoMoi.subtract(chiSoCu);
    }
}
