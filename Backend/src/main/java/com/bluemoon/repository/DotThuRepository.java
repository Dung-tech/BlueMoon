package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng dot_thu / Data access for dot_thu. */
public interface DotThuRepository extends JpaRepository<DotThu, Long> {

    boolean existsByMaDot(String maDot);

    Optional<DotThu> findByMaDot(String maDot);

    List<DotThu> findAllByOrderByTuNgayDescIdDesc();

    List<DotThu> findByLoaiAndTrangThaiOrderByTuNgayDescIdDesc(DotThu.Loai loai, DotThu.TrangThai trangThai);
}
