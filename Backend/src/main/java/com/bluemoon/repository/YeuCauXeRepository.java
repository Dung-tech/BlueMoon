package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng yeu_cau_xe / Data access for yeu_cau_xe. */
public interface YeuCauXeRepository extends JpaRepository<YeuCauXe, Long> {
    @Query("select y from YeuCauXe y join fetch y.canHo left join fetch y.dangKyXe left join fetch y.cuDan where (:canHoId is null or y.canHo.id = :canHoId) and (:trangThai is null or y.trangThai = :trangThai) and (:loai is null or y.loaiYeuCau = :loai) order by y.createdAt desc, y.id desc")
    List<YeuCauXe> search(@Param("canHoId") Long canHoId, @Param("trangThai") YeuCauXe.TrangThai trangThai,
                          @Param("loai") YeuCauXe.Loai loai, org.springframework.data.domain.Pageable page);

    @Query("select y from YeuCauXe y join fetch y.canHo left join fetch y.dangKyXe left join fetch y.cuDan where y.id = :id")
    Optional<YeuCauXe> findDetail(@Param("id") Long id);

    long countByTrangThai(YeuCauXe.TrangThai trangThai);

    long countByCanHoIdAndTrangThai(Long canHoId, YeuCauXe.TrangThai trangThai);

    boolean existsByDangKyXeIdAndTrangThai(Long dangKyXeId, YeuCauXe.TrangThai trangThai);

    boolean existsByLoaiYeuCauAndBienSoAndTrangThai(YeuCauXe.Loai loai, String bienSo, YeuCauXe.TrangThai trangThai);

    @Query("select y from YeuCauXe y where y.canHo.id = :canHoId and y.trangThai = :trangThai")
    List<YeuCauXe> findByCanHoAndTrangThai(@Param("canHoId") Long canHoId, @Param("trangThai") YeuCauXe.TrangThai trangThai);
}
