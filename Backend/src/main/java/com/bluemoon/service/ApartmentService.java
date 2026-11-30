package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.dto.Requests.CanHoRequest;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.CuTruRepository;
import com.bluemoon.repository.DangKyXeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Nghiệp vụ căn hộ / Apartment business logic.
 */
@Service
public class ApartmentService {
    private final CanHoRepository canHoRepo;
    private final CuTruRepository cuTruRepo;
    private final DangKyXeRepository xeRepo;

    public ApartmentService(CanHoRepository canHoRepo, CuTruRepository cuTruRepo, DangKyXeRepository xeRepo) {
        this.canHoRepo = canHoRepo;
        this.cuTruRepo = cuTruRepo;
        this.xeRepo = xeRepo;
    }

    @Transactional(readOnly = true)
    public List<CanHoRes> search(Integer tang, CanHo.LoaiCan loai, CanHo.TrangThai trangThai, String q) {
        String keyword = (q == null || q.isBlank()) ? null : q.trim();
        return canHoRepo.search(tang, loai, trangThai, keyword).stream().map(CanHoRes::of).toList();
    }

    public CanHo getEntity(Long id) {
        return canHoRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ #" + id));
    }

    @Transactional(readOnly = true)
    public CanHoDetail detail(Long id) {
        CanHo c = getEntity(id);
        return new CanHoDetail(CanHoRes.of(c),
                cuTruRepo.findActiveByCanHo(id).stream().map(CuTruRes::of).toList(),
                xeRepo.search(id, true).stream().map(DangKyXeRes::of).toList());
    }

    @Transactional
    public CanHoRes create(CanHoRequest r) {
        if (canHoRepo.existsBySoCan(r.soCan().trim())) {
            throw ApiException.conflict("Số căn " + r.soCan() + " đã tồn tại");
        }
        validateFloor(r);
        CanHo c = new CanHo();
        apply(c, r);
        return CanHoRes.of(canHoRepo.save(c));
    }

    @Transactional
    public CanHoRes update(Long id, CanHoRequest r) {
        CanHo c = getEntity(id);
        canHoRepo.findBySoCan(r.soCan().trim()).filter(o -> !o.getId().equals(id)).ifPresent(o -> {
            throw ApiException.conflict("Số căn " + r.soCan() + " đã tồn tại");
        });
        validateFloor(r);
        apply(c, r);
        return CanHoRes.of(c);
    }

    @Transactional
    public void delete(Long id) {
        CanHo c = getEntity(id);
        if (!cuTruRepo.findActiveByCanHo(id).isEmpty()) {
            throw ApiException.conflict("Căn hộ đang có cư dân, không thể xóa");
        }
        canHoRepo.delete(c);
        canHoRepo.flush();
    }

    /** Kiểm tra loại căn khớp cấu trúc 30 tầng / validate unit type vs 30-floor layout. */
    static void validateFloor(CanHoRequest r) {
        CanHo.LoaiCan expected = expectedType(r.tang());
        if (expected != r.loaiCan()) {
            throw ApiException.badRequest("Tầng " + r.tang() + " chỉ dành cho loại " + expected);
        }
    }

    public static CanHo.LoaiCan expectedType(int tang) {
        if (tang == 1) return CanHo.LoaiCan.KIOT;
        if (tang <= 5) return CanHo.LoaiCan.DICH_VU;
        if (tang <= 29) return CanHo.LoaiCan.CAN_HO;
        return CanHo.LoaiCan.PENTHOUSE;
    }

    private void apply(CanHo c, CanHoRequest r) {
        c.setSoCan(r.soCan().trim());
        c.setTang(r.tang());
        c.setDienTich(r.dienTich());
        c.setLoaiCan(r.loaiCan());
        c.setTrangThai(r.trangThai());
        c.setGhiChu(r.ghiChu());
    }
}
