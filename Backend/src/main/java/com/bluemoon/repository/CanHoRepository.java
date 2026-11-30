package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng can_ho / Data access for can_ho. */
public interface CanHoRepository extends JpaRepository<CanHo, Long> {

    Optional<CanHo> findBySoCan(String soCan);

    boolean existsBySoCan(String soCan);

    long countByTrangThai(CanHo.TrangThai trangThai);

    long countByLoaiCan(CanHo.LoaiCan loaiCan);

    List<CanHo> findByTrangThaiNotOrderByTangAscSoCanAsc(CanHo.TrangThai trangThai);

    @Query("""
            select c from CanHo c
            where (:tang is null or c.tang = :tang)
              and (:loai is null or c.loaiCan = :loai)
              and (:trangThai is null or c.trangThai = :trangThai)
              and (:q is null or lower(c.soCan) like lower(concat('%', :q, '%')))
            order by c.tang asc, c.soCan asc
            """)
    List<CanHo> search(@Param("tang") Integer tang, @Param("loai") CanHo.LoaiCan loai,
                       @Param("trangThai") CanHo.TrangThai trangThai, @Param("q") String q);
}
