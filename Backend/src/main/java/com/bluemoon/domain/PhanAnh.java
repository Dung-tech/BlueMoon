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

/** Phản ánh / yêu cầu dịch vụ của cư dân / Resident feedback. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "phan_anh")
public class PhanAnh extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tieu_de", nullable = false, length = 200)
    private String tieuDe;

    @Column(name = "noi_dung", nullable = false, length = 4000)
    private String noiDung;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "danh_muc", nullable = false, length = 20)
    private DanhMuc danhMuc;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "trang_thai", nullable = false, length = 20)
    private TrangThai trangThai = TrangThai.MOI;

    @Column(name = "phan_hoi", length = 4000)
    private String phanHoi;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "can_ho_id")
    private CanHo canHo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "nguoi_gui_id", nullable = false)
    private TaiKhoan nguoiGui;

    public enum DanhMuc { KY_THUAT, VE_SINH, AN_NINH, THU_PHI, KHAC }

    public enum TrangThai { MOI, DANG_XU_LY, DA_XU_LY, TU_CHOI }
}
