package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng cu_tru / Data access for cu_tru. */
public interface CuTruRepository extends JpaRepository<CuTru, Long> {

    @Query("select t from CuTru t join fetch t.cuDan join fetch t.canHo where t.canHo.id = :canHoId and t.denNgay is null order by t.laChuHo desc, t.id asc")
    List<CuTru> findActiveByCanHo(@Param("canHoId") Long canHoId);

    @Query("select t from CuTru t join fetch t.cuDan join fetch t.canHo where t.cuDan.id = :cuDanId and t.denNgay is null order by t.id desc")
    List<CuTru> findActiveByCuDan(@Param("cuDanId") Long cuDanId);

    @Query("select t from CuTru t join fetch t.cuDan join fetch t.canHo where (:canHoId is null or t.canHo.id = :canHoId) and (:loai is null or t.loaiCuTru = :loai) and (:active = false or t.denNgay is null) order by t.canHo.soCan asc, t.laChuHo desc")
    List<CuTru> search(@Param("canHoId") Long canHoId, @Param("loai") CuTru.LoaiCuTru loai, @Param("active") boolean active);

    long countByLoaiCuTruAndDenNgayIsNull(CuTru.LoaiCuTru loai);

    boolean existsByCanHoIdAndLaChuHoTrueAndDenNgayIsNull(Long canHoId);

    @Query("select count(distinct t.cuDan.id) from CuTru t where t.denNgay is null")
    long countActiveResidents();
}
