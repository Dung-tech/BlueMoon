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

    @Query("select p from PhanAnh p left join fetch p.canHo left join fetch p.nguoiGui where (:trangThai is null or p.trangThai = :trangThai) order by p.createdAt desc, p.id desc")
    List<PhanAnh> search(@Param("trangThai") PhanAnh.TrangThai trangThai);

    @Query("select p from PhanAnh p left join fetch p.canHo left join fetch p.nguoiGui where p.nguoiGui.id = :taiKhoanId order by p.createdAt desc, p.id desc")
    List<PhanAnh> findByNguoiGui(@Param("taiKhoanId") Long taiKhoanId);

    long countByTrangThai(PhanAnh.TrangThai trangThai);

    /** Số phản ánh của một tài khoản kể từ mốc thời gian (giới hạn tần suất) / feedback count since a moment (rate limit). */
    long countByNguoiGuiIdAndCreatedAtAfter(Long taiKhoanId, java.time.LocalDateTime since);

    @Query("select p from PhanAnh p where p.nguoiGui.id = :taiKhoanId and p.createdAt > :since")
    List<PhanAnh> findRecentByNguoiGui(@Param("taiKhoanId") Long taiKhoanId, @Param("since") java.time.LocalDateTime since);

    /** Gỡ liên kết tài khoản khỏi phản ánh khi tài khoản bị xóa (giữ ảnh chụp tên) / detach feedback from a removed account. */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("update PhanAnh p set p.nguoiGui = null where p.nguoiGui.id = :taiKhoanId")
    int detachAccount(@Param("taiKhoanId") Long taiKhoanId);

    /** Ẩn danh tên người gửi của hộ đã chuyển đi / anonymise sender names of a moved-out household. */
    @org.springframework.data.jpa.repository.Modifying(flushAutomatically = true, clearAutomatically = false)
    @Query("update PhanAnh p set p.tenNguoiGui = :ten where p.canHo.id = :canHoId and p.nguoiGui is null and p.createdAt <= :den")
    int anonymiseSender(@Param("canHoId") Long canHoId, @Param("den") java.time.LocalDateTime den, @Param("ten") String ten);
}
