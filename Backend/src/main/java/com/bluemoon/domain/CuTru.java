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

/** Cư trú: quan hệ cư dân - căn hộ, thường trú/tạm trú/tạm vắng / Residency record. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cu_tru")
public class CuTru extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cu_dan_id", nullable = false)
    private CuDan cuDan;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "can_ho_id", nullable = false)
    private CanHo canHo;

    @Column(name = "la_chu_ho", nullable = false)
    private boolean laChuHo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "quan_he_chu_ho", nullable = false, length = 20)
    private QuanHe quanHeChuHo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "loai_cu_tru", nullable = false, length = 20)
    private LoaiCuTru loaiCuTru;

    @Column(name = "tu_ngay", nullable = false)
    private LocalDate tuNgay;

    @Column(name = "den_ngay")
    private LocalDate denNgay;

    @Column(name = "ghi_chu")
    private String ghiChu;

    public enum QuanHe { CHU_HO, VO_CHONG, CON, BO_ME, ANH_CHI_EM, NGUOI_THUE, KHAC }

    public enum LoaiCuTru { THUONG_TRU, TAM_TRU, TAM_VANG }
}
