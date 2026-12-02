package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.CuTru;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.CuTruRepository;
import com.bluemoon.security.AppUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Cổng cư dân: xác định căn hộ của người đăng nhập / Resident portal helpers.
 */
@Service
public class ResidentPortalService {
    private final CuTruRepository cuTruRepo;
    private final CanHoRepository canHoRepo;
    private final ApartmentService apartmentService;

    public ResidentPortalService(CuTruRepository cuTruRepo, CanHoRepository canHoRepo, ApartmentService apartmentService) {
        this.cuTruRepo = cuTruRepo;
        this.canHoRepo = canHoRepo;
        this.apartmentService = apartmentService;
    }

    /** Căn hộ đang cư trú của tài khoản / the account's current apartment id. */
    @Transactional(readOnly = true)
    public Long myCanHoId(AppUser user) {
        if (user.canHoId() != null) {
            return user.canHoId();
        }
        if (user.cuDanId() == null) {
            throw ApiException.notFound("Tài khoản chưa được liên kết với cư dân nào");
        }
        List<CuTru> active = cuTruRepo.findActiveByCuDan(user.cuDanId());
        if (active.isEmpty()) {
            throw ApiException.notFound("Cư dân chưa đăng ký cư trú tại căn hộ nào");
        }
        return active.get(0).getCanHo().getId();
    }

    public CanHo myCanHo(AppUser user) {
        return canHoRepo.findById(myCanHoId(user)).orElseThrow();
    }

    @Transactional(readOnly = true)
    public CanHoDetail myApartment(AppUser user) {
        return apartmentService.detail(myCanHoId(user));
    }
}
