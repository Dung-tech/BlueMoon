package com.bluemoon.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Tệp biểu mẫu đính kèm yêu cầu xe (PDF/ảnh) / attachment of a vehicle request (PDF or image). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "yeu_cau_xe_tep")
public class YeuCauXeTep extends Auditable {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "yeu_cau_xe_id", nullable = false, unique = true)
    private YeuCauXe yeuCauXe;

    @Column(name = "ten_tep", nullable = false, length = 255)
    private String tenTep;

    @Column(name = "loai_noi_dung", nullable = false, length = 100)
    private String loaiNoiDung;

    @Column(name = "kich_thuoc", nullable = false)
    private long kichThuoc;

    @Lob
    @Column(name = "noi_dung", nullable = false, columnDefinition = "longblob")
    private byte[] noiDung;
}
