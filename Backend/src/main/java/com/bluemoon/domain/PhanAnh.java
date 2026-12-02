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

    /** Null khi tài khoản người gửi đã bị xóa lúc chuyển đi / null once the sender's account was removed (move-out). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nguoi_gui_id")
    private TaiKhoan nguoiGui;

    /** Ảnh chụp tên người gửi và số căn để vẫn đọc được sau khi xóa tài khoản / sender snapshot. */
    @Column(name = "ten_nguoi_gui", length = 100)
    private String tenNguoiGui;

    @Column(name = "so_can_gui", length = 20)
    private String soCanGui;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vi_tri", nullable = false, length = 20)
    private ViTri viTri = ViTri.KHAC;

    @Column(name = "ngay_xay_ra")
    private java.time.LocalDate ngayXayRa;

    public enum DanhMuc { KY_THUAT, VE_SINH, AN_NINH, THU_PHI, KHAC }

    public enum TrangThai { MOI, DANG_XU_LY, DA_XU_LY, TU_CHOI }

    public enum ViTri { TRONG_CAN_HO, HANH_LANG, THANG_MAY, HAM_XE, SANH_CHUNG, KHAC }
}
