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

/** Đợt thu (kỳ hàng tháng hoặc đợt đóng góp) / Collection period. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "dot_thu")
public class DotThu extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ma_dot", nullable = false, length = 30)
    private String maDot;

    @Column(nullable = false, length = 150)
    private String ten;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Loai loai;

    @Column(name = "tu_ngay", nullable = false)
    private LocalDate tuNgay;

    @Column(name = "den_ngay", nullable = false)
    private LocalDate denNgay;

    @Column(name = "han_nop", nullable = false)
    private LocalDate hanNop;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "trang_thai", nullable = false, length = 20)
    private TrangThai trangThai = TrangThai.MO;

    public enum Loai { HANG_THANG, DONG_GOP }

    public enum TrangThai { MO, DONG }
}
