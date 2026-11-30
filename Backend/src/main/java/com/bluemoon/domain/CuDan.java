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

/** Cư dân (bảng cu_dan) / Resident person. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cu_dan")
public class CuDan extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ho_ten", nullable = false, length = 100)
    private String hoTen;

    @Column(name = "ngay_sinh")
    private LocalDate ngaySinh;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "gioi_tinh", length = 10)
    private GioiTinh gioiTinh;

    @Column(length = 20)
    private String cccd;

    @Column(name = "so_dien_thoai", length = 20)
    private String soDienThoai;

    @Column(length = 120)
    private String email;

    @Column(name = "nghe_nghiep", length = 100)
    private String ngheNghiep;

    @Column(name = "que_quan", length = 150)
    private String queQuan;

    public enum GioiTinh { NAM, NU, KHAC }
}
