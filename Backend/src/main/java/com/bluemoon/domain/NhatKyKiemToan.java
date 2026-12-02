package com.bluemoon.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Dòng nhật ký kiểm toán (chỉ thêm, không sửa) / append-only audit-log entry. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "nhat_ky_kiem_toan")
public class NhatKyKiemToan extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "thoi_diem", nullable = false)
    private LocalDateTime thoiDiem;

    @Column(name = "hanh_dong", nullable = false, length = 40)
    private String hanhDong;

    @Column(name = "doi_tuong", nullable = false, length = 30)
    private String doiTuong;

    @Column(name = "doi_tuong_id")
    private Long doiTuongId;

    @Column(name = "can_ho_id")
    private Long canHoId;

    @Column(name = "so_can", length = 20)
    private String soCan;

    @Column(name = "chi_tiet", length = 1000)
    private String chiTiet;

    @Column(name = "nguoi_thuc_hien_id")
    private Long nguoiThucHienId;

    @Column(name = "nguoi_thuc_hien", length = 100)
    private String nguoiThucHien;
}
