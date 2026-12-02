package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng hoa_don / Data access for hoa_don. */
public interface HoaDonRepository extends JpaRepository<HoaDon, Long> {

    boolean existsByCanHoIdAndDotThuId(Long canHoId, Long dotThuId);

    java.util.Optional<HoaDon> findByCanHoIdAndDotThuId(Long canHoId, Long dotThuId);

    @Query("select h from HoaDon h join fetch h.canHo join fetch h.dotThu where (:dotThuId is null or h.dotThu.id = :dotThuId) and (:trangThai is null or h.trangThai = :trangThai) and (:canHoId is null or h.canHo.id = :canHoId) order by h.dotThu.tuNgay desc, h.canHo.soCan asc")
    List<HoaDon> search(@Param("dotThuId") Long dotThuId, @Param("trangThai") HoaDon.TrangThai trangThai, @Param("canHoId") Long canHoId);

    long countByTrangThai(HoaDon.TrangThai trangThai);

    @Query("select coalesce(sum(h.tongTien), 0) from HoaDon h")
    BigDecimal sumTongTien();

    @Query("select coalesce(sum(h.daThanhToan), 0) from HoaDon h")
    BigDecimal sumDaThanhToan();

    @Query("select h.dotThu.id, h.dotThu.maDot, h.dotThu.ten, count(h), coalesce(sum(h.tongTien),0), coalesce(sum(h.daThanhToan),0), sum(case when h.trangThai = :paid then 1 else 0 end) from HoaDon h group by h.dotThu.id, h.dotThu.maDot, h.dotThu.ten, h.dotThu.tuNgay order by h.dotThu.tuNgay desc")
    List<Object[]> statsByDotThu(@Param("paid") HoaDon.TrangThai paid);
}
