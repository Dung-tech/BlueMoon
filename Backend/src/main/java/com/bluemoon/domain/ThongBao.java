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

/** Thông báo (can_ho = null: toàn chung cư) / Notification. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "thong_bao")
public class ThongBao extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tieu_de", nullable = false, length = 200)
    private String tieuDe;

    @Column(name = "noi_dung", nullable = false, length = 4000)
    private String noiDung;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Loai loai;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "can_ho_id")
    private CanHo canHo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nguoi_tao_id")
    private TaiKhoan nguoiTao;

    public enum Loai { CHUNG, THU_PHI, KHAN_CAP, SU_KIEN }
}
