package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng cu_dan / Data access for cu_dan. */
public interface CuDanRepository extends JpaRepository<CuDan, Long> {

    boolean existsByCccd(String cccd);

    @Query("""
            select d from CuDan d
            where (:q is null or lower(d.hoTen) like lower(concat('%', :q, '%'))
                   or d.cccd like concat('%', :q, '%')
                   or d.soDienThoai like concat('%', :q, '%'))
            order by d.hoTen asc
            """)
    List<CuDan> search(@Param("q") String q);
}
