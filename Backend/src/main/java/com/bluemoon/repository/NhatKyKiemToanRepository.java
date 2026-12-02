package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng nhat_ky_kiem_toan / Data access for the audit log. */
public interface NhatKyKiemToanRepository extends JpaRepository<NhatKyKiemToan, Long> {
    @Query("select n from NhatKyKiemToan n where (:canHoId is null or n.canHoId = :canHoId) order by n.thoiDiem desc, n.id desc")
    List<NhatKyKiemToan> search(@Param("canHoId") Long canHoId, org.springframework.data.domain.Pageable page);
}
