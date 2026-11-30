package com.bluemoon;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.CuTru;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.TaiKhoanRepository;
import com.bluemoon.service.ApartmentService;
import com.bluemoon.service.AuthService;
import com.bluemoon.service.PeopleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Kiểm thử đăng nhập/đổi mật khẩu, căn hộ, cư trú / Auth, apartment and residency tests. */
@SpringBootTest
@Transactional
class AuthAndPeopleServiceTest {
    @Autowired
    AuthService auth;
    @Autowired
    PeopleService people;
    @Autowired
    ApartmentService apartments;
    @Autowired
    TaiKhoanRepository taiKhoanRepo;
    @Autowired
    CanHoRepository canHoRepo;

    @Test
    void changePasswordRequiresCurrentPassword() {
        Long id = taiKhoanRepo.findByTenDangNhap("cu_dan2").orElseThrow().getId();
        assertThatThrownBy(() -> auth.changePassword(id, new ChangePasswordRequest("wrong", "NewPass@123")))
                .isInstanceOf(ApiException.class);
        auth.changePassword(id, new ChangePasswordRequest("Cudan@123", "NewPass@123"));
        assertThat(auth.login(new LoginRequest("cu_dan2", "NewPass@123")).token()).isNotBlank();
    }

    @Test
    void apartmentTypeMustMatchFloor() {
        assertThatThrownBy(() -> apartments.create(new CanHoRequest("X1", 10, BigDecimal.valueOf(70),
                CanHo.LoaiCan.PENTHOUSE, CanHo.TrangThai.TRONG, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("CAN_HO");
        assertThat(apartments.create(new CanHoRequest("X2", 10, BigDecimal.valueOf(70),
                CanHo.LoaiCan.CAN_HO, CanHo.TrangThai.TRONG, null)).id()).isNotNull();
    }

    @Test
    void duplicateApartmentNumberIsRejected() {
        assertThatThrownBy(() -> apartments.create(new CanHoRequest("1205", 12, BigDecimal.valueOf(62),
                CanHo.LoaiCan.CAN_HO, CanHo.TrangThai.TRONG, null)))
                .isInstanceOf(ApiException.class);
    }

    @Test
    void onlyOneActiveHeadPerApartmentAndTamTruWorks() {
        Long canHo = canHoRepo.findBySoCan("1205").orElseThrow().getId();
        Long newcomer = people.createResident(new CuDanRequest("Phạm Văn Khách", LocalDate.of(1990, 1, 1), null,
                "099999999999", null, null, null, null)).id();
        assertThatThrownBy(() -> people.createResidency(new CuTruRequest(newcomer, canHo, true, CuTru.QuanHe.CHU_HO,
                CuTru.LoaiCuTru.THUONG_TRU, LocalDate.now(), null, null)))
                .isInstanceOf(ApiException.class).hasMessageContaining("chủ hộ");
        var tamTru = people.createResidency(new CuTruRequest(newcomer, canHo, false, CuTru.QuanHe.KHAC,
                CuTru.LoaiCuTru.TAM_TRU, LocalDate.now(), null, "Người thân đến ở tạm"));
        assertThat(tamTru.loaiCuTru()).isEqualTo(CuTru.LoaiCuTru.TAM_TRU);
        assertThat(people.endResidency(tamTru.id(), LocalDate.now().plusDays(30)).denNgay()).isNotNull();
    }

    @Test
    void duplicateCccdIsRejected() {
        people.createResident(new CuDanRequest("A", null, null, "012345678901", null, null, null, null));
        assertThatThrownBy(() -> people.createResident(new CuDanRequest("B", null, null, "012345678901", null, null, null, null)))
                .isInstanceOf(ApiException.class);
    }
}
