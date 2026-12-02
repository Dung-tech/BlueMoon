package com.bluemoon.repository;

import com.bluemoon.domain.NoiQuy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Truy cập dữ liệu bảng noi_quy / Data access for noi_quy. */
public interface NoiQuyRepository extends JpaRepository<NoiQuy, Long> {

    List<NoiQuy> findAllByOrderByThuTuAscIdAsc();

    List<NoiQuy> findByHieuLucTrueOrderByThuTuAscIdAsc();
}
