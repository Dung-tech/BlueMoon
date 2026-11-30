package com.bluemoon.repository;

import com.bluemoon.domain.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Truy cập dữ liệu bảng khoan_thu / Data access for khoan_thu. */
public interface KhoanThuRepository extends JpaRepository<KhoanThu, Long> {

    Optional<KhoanThu> findByMa(String ma);

    boolean existsByMa(String ma);

    List<KhoanThu> findAllByOrderByIdAsc();

    List<KhoanThu> findByLoaiAndKichHoatTrue(KhoanThu.Loai loai);
}
