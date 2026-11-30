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

/** Danh mục khoản thu / Fee type catalog. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "khoan_thu")
public class KhoanThu extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String ma;

    @Column(nullable = false, length = 150)
    private String ten;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Loai loai;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "cach_tinh", nullable = false, length = 20)
    private CachTinh cachTinh;

    @Column(name = "don_gia", nullable = false, precision = 15, scale = 2)
    private BigDecimal donGia;

    @Column(name = "don_vi", nullable = false, length = 30)
    private String donVi;

    @Column(name = "bat_buoc", nullable = false)
    private boolean batBuoc;

    @Column(name = "kich_hoat", nullable = false)
    private boolean kichHoat = true;

    @Column(name = "mo_ta", length = 500)
    private String moTa;

    public enum Loai { DICH_VU, QUAN_LY, GUI_XE, DIEN, NUOC, INTERNET, DONG_GOP }

    /** Cách tính tiền / how the amount is computed. */
    public enum CachTinh { THEO_M2, THEO_XE, THEO_CHI_SO, CO_DINH, TU_NGUYEN }
}
