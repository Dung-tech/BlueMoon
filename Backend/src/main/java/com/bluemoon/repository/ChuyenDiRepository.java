package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng chuyen_di / Data access for chuyen_di. */
public interface ChuyenDiRepository extends JpaRepository<ChuyenDi, Long> {
    @Query("select c from ChuyenDi c where (:canHoId is null or c.canHo.id = :canHoId) order by c.ngayChuyenDi desc, c.id desc")
    List<ChuyenDi> search(@Param("canHoId") Long canHoId);
}
