package com.bluemoon.service;

import com.bluemoon.domain.DangKyXe;
import com.bluemoon.dto.Requests.DangKyXeRequest;
import com.bluemoon.dto.Responses.DangKyXeRes;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.CuDanRepository;
import com.bluemoon.repository.DangKyXeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

/**
 * Đăng ký / hủy đăng ký phương tiện (V2) / Vehicle registration (V2).
 */
@Service
public class VehicleService {
    private final DangKyXeRepository xeRepo;
    private final CanHoRepository canHoRepo;
    private final CuDanRepository cuDanRepo;

    public VehicleService(DangKyXeRepository xeRepo, CanHoRepository canHoRepo, CuDanRepository cuDanRepo) {
        this.xeRepo = xeRepo;
        this.canHoRepo = canHoRepo;
        this.cuDanRepo = cuDanRepo;
    }

    @Transactional(readOnly = true)
    public List<DangKyXeRes> search(Long canHoId, boolean active) {
        return xeRepo.search(canHoId, active).stream().map(DangKyXeRes::of).toList();
    }

    @Transactional
    public DangKyXeRes create(DangKyXeRequest r) {
        String bienSo = normalize(r.bienSo());
        if (xeRepo.existsByBienSoAndDenNgayIsNull(bienSo)) {
            throw ApiException.conflict("Biển số " + bienSo + " đang được đăng ký");
        }
        DangKyXe x = new DangKyXe();
        x.setBienSo(bienSo);
        apply(x, r);
        x.setTuNgay(r.tuNgay() == null ? LocalDate.now() : r.tuNgay());
        return DangKyXeRes.of(xeRepo.save(x));
    }

    @Transactional
    public DangKyXeRes update(Long id, DangKyXeRequest r) {
        DangKyXe x = get(id);
        String bienSo = normalize(r.bienSo());
        if (!bienSo.equals(x.getBienSo()) && xeRepo.existsByBienSoAndDenNgayIsNull(bienSo)) {
            throw ApiException.conflict("Biển số " + bienSo + " đang được đăng ký");
        }
        x.setBienSo(bienSo);
        apply(x, r);
        if (r.tuNgay() != null) x.setTuNgay(r.tuNgay());
        return DangKyXeRes.of(x);
    }

    /** Hủy đăng ký (giữ lịch sử) / deregister while keeping history. */
    @Transactional
    public DangKyXeRes end(Long id, LocalDate denNgay) {
        DangKyXe x = get(id);
        x.setDenNgay(denNgay == null ? LocalDate.now() : denNgay);
        return DangKyXeRes.of(x);
    }

    private DangKyXe get(Long id) {
        return xeRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy phương tiện #" + id));
    }

    private void apply(DangKyXe x, DangKyXeRequest r) {
        x.setCanHo(canHoRepo.findById(r.canHoId()).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ")));
        x.setCuDan(r.cuDanId() == null ? null
                : cuDanRepo.findById(r.cuDanId()).orElseThrow(() -> ApiException.notFound("Không tìm thấy cư dân")));
        x.setLoaiXe(r.loaiXe());
        x.setHangXe(r.hangXe());
        x.setMauXe(r.mauXe());
    }

    static String normalize(String bienSo) {
        return bienSo.trim().toUpperCase(Locale.ROOT).replaceAll("\\s+", "");
    }
}
