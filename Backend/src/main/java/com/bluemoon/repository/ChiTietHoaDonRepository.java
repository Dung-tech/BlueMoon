package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng chi_tiet_hoa_don / Data access for chi_tiet_hoa_don. */
public interface ChiTietHoaDonRepository extends JpaRepository<ChiTietHoaDon, Long> {

    @Query("select c.khoanThu.ten, coalesce(sum(c.thanhTien), 0) from ChiTietHoaDon c group by c.khoanThu.id, c.khoanThu.ten order by c.khoanThu.id")
    List<Object[]> sumByKhoanThu();
}
