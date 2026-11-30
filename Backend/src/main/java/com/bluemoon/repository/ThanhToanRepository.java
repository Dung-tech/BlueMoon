package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng thanh_toan / Data access for thanh_toan. */
public interface ThanhToanRepository extends JpaRepository<ThanhToan, Long> {

    @Query("select t from ThanhToan t join fetch t.hoaDon h join fetch h.canHo join fetch h.dotThu left join fetch t.nguoiGhiNhan where (:hoaDonId is null or h.id = :hoaDonId) and (:canHoId is null or h.canHo.id = :canHoId) order by t.thoiDiem desc, t.id desc")
    List<ThanhToan> search(@Param("hoaDonId") Long hoaDonId, @Param("canHoId") Long canHoId);

    boolean existsByMaGiaoDich(String maGiaoDich);
}
