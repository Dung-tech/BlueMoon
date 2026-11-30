package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng phan_anh / Data access for phan_anh. */
public interface PhanAnhRepository extends JpaRepository<PhanAnh, Long> {

    @Query("select p from PhanAnh p left join fetch p.canHo join fetch p.nguoiGui where (:trangThai is null or p.trangThai = :trangThai) order by p.createdAt desc, p.id desc")
    List<PhanAnh> search(@Param("trangThai") PhanAnh.TrangThai trangThai);

    @Query("select p from PhanAnh p left join fetch p.canHo join fetch p.nguoiGui where p.nguoiGui.id = :taiKhoanId order by p.createdAt desc, p.id desc")
    List<PhanAnh> findByNguoiGui(@Param("taiKhoanId") Long taiKhoanId);

    long countByTrangThai(PhanAnh.TrangThai trangThai);
}
