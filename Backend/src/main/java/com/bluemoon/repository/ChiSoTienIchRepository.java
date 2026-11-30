package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng chi_so_tien_ich / Data access for chi_so_tien_ich. */
public interface ChiSoTienIchRepository extends JpaRepository<ChiSoTienIch, Long> {

    @Query("select c from ChiSoTienIch c join fetch c.canHo join fetch c.dotThu where (:dotThuId is null or c.dotThu.id = :dotThuId) and (:canHoId is null or c.canHo.id = :canHoId) order by c.canHo.soCan asc, c.loai asc")
    List<ChiSoTienIch> search(@Param("dotThuId") Long dotThuId, @Param("canHoId") Long canHoId);

    Optional<ChiSoTienIch> findByCanHoIdAndDotThuIdAndLoai(Long canHoId, Long dotThuId, ChiSoTienIch.Loai loai);

    List<ChiSoTienIch> findByCanHoIdAndDotThuId(Long canHoId, Long dotThuId);
}
