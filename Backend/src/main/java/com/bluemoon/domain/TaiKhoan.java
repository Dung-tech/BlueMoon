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

/** Tài khoản đăng nhập / Login account (ADMIN or RESIDENT). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "tai_khoan")
public class TaiKhoan extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ten_dang_nhap", nullable = false, length = 50)
    private String tenDangNhap;

    @Column(name = "mat_khau_hash", nullable = false, length = 100)
    private String matKhauHash;

    @Column(name = "ho_ten", nullable = false, length = 100)
    private String hoTen;

    @Column(length = 120)
    private String email;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vai_tro", nullable = false, length = 20)
    private VaiTro vaiTro;

    @Column(name = "kich_hoat", nullable = false)
    private boolean kichHoat = true;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cu_dan_id")
    private CuDan cuDan;

    /** Căn hộ sở hữu tài khoản (mỗi căn một tài khoản) / apartment this account belongs to (one per apartment). */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "can_ho_id", unique = true)
    private CanHo canHo;

    /** Bắt đổi mật khẩu ở lần đăng nhập đầu / must change the generated password on first login. */
    @Column(name = "must_change_password", nullable = false)
    private boolean mustChangePassword = false;

    @Column(name = "lan_dang_nhap_cuoi")
    private LocalDateTime lanDangNhapCuoi;

    public enum VaiTro { ADMIN, RESIDENT }
}
