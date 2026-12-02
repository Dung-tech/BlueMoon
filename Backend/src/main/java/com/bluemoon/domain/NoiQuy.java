package com.bluemoon.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Một mục nội quy tòa nhà / a building-rule entry (admin-edited, residents read-only). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "noi_quy")
public class NoiQuy extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "tieu_de", nullable = false, length = 200)
    private String tieuDe;

    @Column(name = "noi_dung", nullable = false, length = 4000)
    private String noiDung;

    @Column(name = "thu_tu", nullable = false)
    private int thuTu = 0;

    @Column(name = "hieu_luc", nullable = false)
    private boolean hieuLuc = true;
}
