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
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Hồ sơ chuyển đi của một hộ: kết quả kiểm tra công nợ, những gì đã kết thúc, hạn lưu trữ và trạng thái ẩn danh.
 * Move-out record: debt check outcome, what was ended, retention deadline and anonymisation state.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "chuyen_di")
public class ChuyenDi extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "can_ho_id", nullable = false)
    private CanHo canHo;

    @Column(name = "so_can", nullable = false, length = 20)
    private String soCan;

    @Column(name = "ten_chu_ho", length = 100)
    private String tenChuHo;

    @Column(name = "ngay_chuyen_di", nullable = false)
    private LocalDate ngayChuyenDi;

    @Column(name = "no_con_lai", nullable = false, precision = 15, scale = 2)
    private BigDecimal noConLai = BigDecimal.ZERO;

    @Column(name = "so_hoa_don_no", nullable = false)
    private int soHoaDonNo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "xac_nhan_no", nullable = false, length = 20)
    private XacNhanNo xacNhanNo = XacNhanNo.KHONG_NO;

    @Column(name = "ghi_chu_no", length = 500)
    private String ghiChuNo;

    @Column(name = "so_cu_tru_ket_thuc", nullable = false)
    private int soCuTruKetThuc;

    @Column(name = "so_xe_ket_thuc", nullable = false)
    private int soXeKetThuc;

    @Column(name = "so_yeu_cau_xe_huy", nullable = false)
    private int soYeuCauXeHuy;

    @Column(name = "tai_khoan_da_xoa", length = 50)
    private String taiKhoanDaXoa;

    @Column(name = "nguoi_thuc_hien_id")
    private Long nguoiThucHienId;

    @Column(name = "nguoi_thuc_hien", length = 100)
    private String nguoiThucHien;

    /** Hết hạn lưu trữ chứng từ kế toán; sau ngày này mới được xóa/ẩn danh toàn bộ / retention deadline. */
    @Column(name = "han_luu_tru", nullable = false)
    private LocalDate hanLuuTru;

    @Column(name = "da_an_danh", nullable = false)
    private boolean daAnDanh;

    @Column(name = "ngay_an_danh")
    private LocalDateTime ngayAnDanh;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "ly_do_an_danh", length = 30)
    private LyDoAnDanh lyDoAnDanh;

    @Column(name = "ghi_chu_an_danh", length = 500)
    private String ghiChuAnDanh;

    @ElementCollection
    @CollectionTable(name = "chuyen_di_cu_dan", joinColumns = @JoinColumn(name = "chuyen_di_id"))
    @Column(name = "cu_dan_id", nullable = false)
    private Set<Long> cuDanIds = new LinkedHashSet<>();

    /** KHONG_NO: không còn nợ; BAO_LUU_NO: còn nợ, BQL xác nhận bảo lưu công nợ / no debt vs debt carried over. */
    public enum XacNhanNo { KHONG_NO, BAO_LUU_NO }

    /** HET_THOI_HAN_LUU_TRU: hết hạn lưu trữ; YEU_CAU_NGHI_DINH_13: chủ thể dữ liệu yêu cầu xóa (NĐ 13/2023). */
    public enum LyDoAnDanh { HET_THOI_HAN_LUU_TRU, YEU_CAU_NGHI_DINH_13 }
}
