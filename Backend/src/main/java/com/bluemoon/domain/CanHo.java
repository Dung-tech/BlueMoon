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

/** Căn hộ (bảng can_ho) / Apartment unit. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "can_ho")
public class CanHo extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "so_can", nullable = false, length = 20)
    private String soCan;

    @Column(nullable = false)
    private Integer tang;

    @Column(name = "dien_tich", nullable = false, precision = 8, scale = 2)
    private BigDecimal dienTich;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "loai_can", nullable = false, length = 20)
    private LoaiCan loaiCan;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "trang_thai", nullable = false, length = 20)
    private TrangThai trangThai;

    @Column(name = "ghi_chu")
    private String ghiChu;

    /** KIOT tầng 1, DICH_VU tầng 2-5, CAN_HO tầng 6-29, PENTHOUSE tầng 30. */
    public enum LoaiCan { KIOT, DICH_VU, CAN_HO, PENTHOUSE }

    /** Trống / đang ở / cho thuê — vacant / occupied / rented. */
    public enum TrangThai { TRONG, DANG_O, CHO_THUE }
}
