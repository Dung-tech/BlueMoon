package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng thong_bao / Data access for thong_bao. */
public interface ThongBaoRepository extends JpaRepository<ThongBao, Long> {

    @Query("select t from ThongBao t left join fetch t.canHo left join fetch t.nguoiTao order by t.createdAt desc, t.id desc")
    List<ThongBao> findAllNewest();

    @Query("select t from ThongBao t left join fetch t.canHo left join fetch t.nguoiTao where t.canHo is null or t.canHo.id = :canHoId order by t.createdAt desc, t.id desc")
    List<ThongBao> findForCanHo(@Param("canHoId") Long canHoId);
}
