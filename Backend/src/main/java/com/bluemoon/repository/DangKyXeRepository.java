package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng dang_ky_xe / Data access for dang_ky_xe. */
public interface DangKyXeRepository extends JpaRepository<DangKyXe, Long> {

    @Query("select x from DangKyXe x join fetch x.canHo left join fetch x.cuDan where (:canHoId is null or x.canHo.id = :canHoId) and (:active = false or x.denNgay is null) order by x.canHo.soCan asc, x.id asc")
    List<DangKyXe> search(@Param("canHoId") Long canHoId, @Param("active") boolean active);

    long countByCanHoIdAndLoaiXeAndDenNgayIsNull(Long canHoId, DangKyXe.LoaiXe loaiXe);

    long countByLoaiXeAndDenNgayIsNull(DangKyXe.LoaiXe loaiXe);

    boolean existsByBienSoAndDenNgayIsNull(String bienSo);

    long countByCanHoIdAndDenNgayIsNull(Long canHoId);
}
