package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.CuDan;
import com.bluemoon.domain.CuTru;
import com.bluemoon.domain.TaiKhoan;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Cư dân, cư trú (tạm trú / tạm vắng) và tài khoản cư dân / Residents, residency and resident accounts.
 */
@Service
public class PeopleService {
    private final CuDanRepository cuDanRepo;
    private final CuTruRepository cuTruRepo;
    private final CanHoRepository canHoRepo;
    private final TaiKhoanRepository taiKhoanRepo;
    private final PasswordEncoder passwordEncoder;

    public PeopleService(CuDanRepository cuDanRepo, CuTruRepository cuTruRepo, CanHoRepository canHoRepo,
                         TaiKhoanRepository taiKhoanRepo, PasswordEncoder passwordEncoder) {
        this.cuDanRepo = cuDanRepo;
        this.cuTruRepo = cuTruRepo;
        this.canHoRepo = canHoRepo;
        this.taiKhoanRepo = taiKhoanRepo;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------- Cư dân / Residents ----------

    @Transactional(readOnly = true)
    public List<CuDanRes> searchResidents(String q) {
        return cuDanRepo.search(q == null || q.isBlank() ? null : q.trim()).stream().map(CuDanRes::of).toList();
    }

    public CuDan getResident(Long id) {
        return cuDanRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy cư dân #" + id));
    }

    @Transactional(readOnly = true)
    public CuDanRes residentDetail(Long id) {
        return CuDanRes.of(getResident(id));
    }

    @Transactional
    public CuDanRes createResident(CuDanRequest r) {
        if (r.cccd() != null && !r.cccd().isBlank() && cuDanRepo.existsByCccd(r.cccd().trim())) {
            throw ApiException.conflict("CCCD " + r.cccd() + " đã tồn tại");
        }
        CuDan d = new CuDan();
        applyResident(d, r);
        return CuDanRes.of(cuDanRepo.save(d));
    }

    @Transactional
    public CuDanRes updateResident(Long id, CuDanRequest r) {
        CuDan d = getResident(id);
        if (r.cccd() != null && !r.cccd().isBlank() && !r.cccd().trim().equals(d.getCccd())
                && cuDanRepo.existsByCccd(r.cccd().trim())) {
            throw ApiException.conflict("CCCD " + r.cccd() + " đã tồn tại");
        }
        applyResident(d, r);
        return CuDanRes.of(d);
    }

    @Transactional
    public void deleteResident(Long id) {
        CuDan d = getResident(id);
        if (!cuTruRepo.findActiveByCuDan(id).isEmpty()) {
            throw ApiException.conflict("Cư dân đang cư trú, hãy kết thúc cư trú trước khi xóa");
        }
        cuDanRepo.delete(d);
        cuDanRepo.flush();
    }

    private void applyResident(CuDan d, CuDanRequest r) {
        d.setHoTen(r.hoTen().trim());
        d.setNgaySinh(r.ngaySinh());
        d.setGioiTinh(r.gioiTinh());
        d.setCccd(r.cccd() == null || r.cccd().isBlank() ? null : r.cccd().trim());
        d.setSoDienThoai(r.soDienThoai());
        d.setEmail(r.email());
        d.setNgheNghiep(r.ngheNghiep());
        d.setQueQuan(r.queQuan());
    }

    // ---------- Cư trú / Residency ----------

    @Transactional(readOnly = true)
    public List<CuTruRes> searchResidency(Long canHoId, CuTru.LoaiCuTru loai, boolean active) {
        return cuTruRepo.search(canHoId, loai, active).stream().map(CuTruRes::of).toList();
    }

    /** Thêm nhân khẩu vào hộ; mỗi căn chỉ 1 chủ hộ hiệu lực / add member; one active head per unit. */
    @Transactional
    public CuTruRes createResidency(CuTruRequest r) {
        CuDan d = getResident(r.cuDanId());
        CanHo c = canHoRepo.findById(r.canHoId()).orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ"));
        validateResidency(r);
        if (r.laChuHo() && r.denNgay() == null && cuTruRepo.existsByCanHoIdAndLaChuHoTrueAndDenNgayIsNull(c.getId())) {
            throw ApiException.conflict("Căn " + c.getSoCan() + " đã có chủ hộ đang hiệu lực");
        }
        CuTru t = new CuTru();
        t.setCuDan(d);
        t.setCanHo(c);
        applyResidency(t, r);
        if (c.getTrangThai() == CanHo.TrangThai.TRONG) {
            c.setTrangThai(r.quanHeChuHo() == CuTru.QuanHe.NGUOI_THUE ? CanHo.TrangThai.CHO_THUE : CanHo.TrangThai.DANG_O);
        }
        return CuTruRes.of(cuTruRepo.save(t));
    }

    @Transactional
    public CuTruRes updateResidency(Long id, CuTruRequest r) {
        CuTru t = cuTruRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy bản ghi cư trú"));
        validateResidency(r);
        if (r.laChuHo() && r.denNgay() == null && !t.isLaChuHo()
                && cuTruRepo.existsByCanHoIdAndLaChuHoTrueAndDenNgayIsNull(t.getCanHo().getId())) {
            throw ApiException.conflict("Căn hộ đã có chủ hộ đang hiệu lực");
        }
        applyResidency(t, r);
        return CuTruRes.of(t);
    }

    /** Kết thúc cư trú (chuyển đi) / end a residency (moved out). */
    @Transactional
    public CuTruRes endResidency(Long id, LocalDate denNgay) {
        CuTru t = cuTruRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy bản ghi cư trú"));
        LocalDate end = denNgay == null ? LocalDate.now() : denNgay;
        if (end.isBefore(t.getTuNgay())) {
            throw ApiException.badRequest("Ngày kết thúc phải sau ngày bắt đầu");
        }
        t.setDenNgay(end);
        return CuTruRes.of(t);
    }

    private void validateResidency(CuTruRequest r) {
        if (r.denNgay() != null && r.denNgay().isBefore(r.tuNgay())) {
            throw ApiException.badRequest("Ngày kết thúc phải sau ngày bắt đầu");
        }
        if (r.laChuHo() != (r.quanHeChuHo() == CuTru.QuanHe.CHU_HO)) {
            throw ApiException.badRequest("Chủ hộ phải có quan hệ CHU_HO và ngược lại");
        }
    }

    private void applyResidency(CuTru t, CuTruRequest r) {
        t.setLaChuHo(r.laChuHo());
        t.setQuanHeChuHo(r.quanHeChuHo());
        t.setLoaiCuTru(r.loaiCuTru());
        t.setTuNgay(r.tuNgay());
        t.setDenNgay(r.denNgay());
        t.setGhiChu(r.ghiChu());
    }

    // ---------- Tài khoản cư dân / Resident accounts ----------

    @Transactional(readOnly = true)
    public List<TaiKhoanRes> listAccounts() {
        return taiKhoanRepo.findAll().stream().map(TaiKhoanRes::of).toList();
    }

    /** Ban quản trị cấp tài khoản cho cư dân / admin registers an account for a resident. */
    @Transactional
    public TaiKhoanRes createResidentAccount(TaiKhoanRequest r) {
        if (taiKhoanRepo.existsByTenDangNhap(r.tenDangNhap().trim())) {
            throw ApiException.conflict("Tên đăng nhập đã tồn tại");
        }
        CuDan d = getResident(r.cuDanId());
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(r.tenDangNhap().trim());
        tk.setMatKhauHash(passwordEncoder.encode(r.matKhau()));
        tk.setHoTen(d.getHoTen());
        tk.setEmail(d.getEmail());
        tk.setVaiTro(TaiKhoan.VaiTro.RESIDENT);
        tk.setCuDan(d);
        return TaiKhoanRes.of(taiKhoanRepo.save(tk));
    }
}
