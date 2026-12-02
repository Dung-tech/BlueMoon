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

/** Đăng ký xe (V2) / Vehicle registration. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "dang_ky_xe")
public class DangKyXe extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "can_ho_id", nullable = false)
    private CanHo canHo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cu_dan_id")
    private CuDan cuDan;

    @Column(name = "bien_so", nullable = false, length = 20)
    private String bienSo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "loai_xe", nullable = false, length = 20)
    private LoaiXe loaiXe;

    @Column(name = "hang_xe", length = 60)
    private String hangXe;

    @Column(name = "mau_xe", length = 30)
    private String mauXe;

    @Column(name = "tu_ngay", nullable = false)
    private LocalDate tuNgay;

    @Column(name = "den_ngay")
    private LocalDate denNgay;

    /** Hiệu lực đến (đặt khi gia hạn được duyệt) / valid until, set when a renewal is approved. */
    @Column(name = "het_han")
    private LocalDate hetHan;

    public enum LoaiXe { XE_MAY, O_TO }
}
