package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng yeu_cau_xe_tep / Data access for attachments. */
public interface YeuCauXeTepRepository extends JpaRepository<YeuCauXeTep, Long> {
    @Query("select t from YeuCauXeTep t where t.yeuCauXe.id = :yeuCauId")
    Optional<YeuCauXeTep> findByYeuCau(@Param("yeuCauId") Long yeuCauId);
}
