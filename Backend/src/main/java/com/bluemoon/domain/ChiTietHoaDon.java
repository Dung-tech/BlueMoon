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

/** Dòng chi tiết hóa đơn (đơn giá được copy) / Invoice line item. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "chi_tiet_hoa_don")
public class ChiTietHoaDon extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hoa_don_id", nullable = false)
    private HoaDon hoaDon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "khoan_thu_id", nullable = false)
    private KhoanThu khoanThu;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "chi_so_id")
    private ChiSoTienIch chiSo;

    @Column(name = "mo_ta")
    private String moTa;

    @Column(name = "so_luong", nullable = false, precision = 12, scale = 2)
    private BigDecimal soLuong;

    @Column(name = "don_gia", nullable = false, precision = 15, scale = 2)
    private BigDecimal donGia;

    @Column(name = "thanh_tien", nullable = false, precision = 15, scale = 2)
    private BigDecimal thanhTien;
}
