package com.bluemoon.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Yêu cầu đăng ký mới / gia hạn / hủy xe do cư dân gửi. Chỉ khi Ban quản trị duyệt mới tạo / đổi / kết thúc
 * bản ghi dang_ky_xe (và mới tính phí gửi xe).
 * Vehicle request from a resident; it changes dang_ky_xe (and therefore billing) only after BQL approval.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "yeu_cau_xe")
public class YeuCauXe extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "can_ho_id", nullable = false)
    private CanHo canHo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "loai_yeu_cau", nullable = false, length = 20)
    private Loai loaiYeuCau;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "trang_thai", nullable = false, length = 20)
    private TrangThai trangThai = TrangThai.CHO_DUYET;

    /** Xe đang đăng ký mà yêu cầu gia hạn / hủy nhắm tới / target vehicle for renew and cancel. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dang_ky_xe_id")
    private DangKyXe dangKyXe;

    @Column(name = "bien_so", nullable = false, length = 20)
    private String bienSo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "loai_xe", nullable = false, length = 20)
    private DangKyXe.LoaiXe loaiXe;

    @Column(name = "hang_xe", length = 60)
    private String hangXe;

    @Column(name = "mau_xe", length = 30)
    private String mauXe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cu_dan_id")
    private CuDan cuDan;

    @Column(name = "ghi_chu", length = 500)
    private String ghiChu;

    @Column(name = "ten_tep", length = 255)
    private String tenTep;

    @Column(name = "nguoi_gui_id")
    private Long nguoiGuiId;

    @Column(name = "nguoi_gui", length = 100)
    private String nguoiGui;

    @Column(name = "ly_do_tu_choi", length = 500)
    private String lyDoTuChoi;

    @Column(name = "nguoi_duyet_id")
    private Long nguoiDuyetId;

    @Column(name = "nguoi_duyet", length = 100)
    private String nguoiDuyet;

    @Column(name = "ngay_duyet")
    private LocalDateTime ngayDuyet;

    public enum Loai { DANG_KY_MOI, GIA_HAN, HUY }

    public enum TrangThai { CHO_DUYET, DA_DUYET, TU_CHOI, DA_HUY }
}
