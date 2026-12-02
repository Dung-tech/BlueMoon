package com.bluemoon.service;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.CuDan;
import com.bluemoon.domain.CuTru;
import com.bluemoon.domain.TaiKhoan;
import com.bluemoon.dto.Requests.*;
import com.bluemoon.dto.Responses.*;
import com.bluemoon.exception.ApiException;
import com.bluemoon.repository.*;
import com.bluemoon.security.PasswordGenerator;
import org.springframework.data.domain.Sort;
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
        return taiKhoanRepo.findAll(Sort.by("id")).stream().map(this::toAccountRes).toList();
    }

    private TaiKhoanRes toAccountRes(TaiKhoan t) {
        CuDan head = null;
        if (t.getCanHo() != null) {
            head = cuTruRepo.findActiveByCanHo(t.getCanHo().getId()).stream().filter(CuTru::isLaChuHo)
                    .map(CuTru::getCuDan).findFirst().orElse(null);
        }
        if (head == null) {
            head = t.getCuDan();
        }
        return TaiKhoanRes.of(t, head);
    }

    /**
     * Ban quản trị cấp tài khoản cho một căn hộ: tên đăng nhập = số căn, mật khẩu tạm do hệ thống sinh
     * (trả về đúng một lần), bắt đổi mật khẩu ở lần đăng nhập đầu, căn hộ chuyển sang "Đang ở".
     * Admin grants the apartment's single account: username = apartment code, generated one-time password.
     */
    @Transactional
    public CapTaiKhoanKetQua createResidentAccount(CapTaiKhoanRequest r) {
        CanHo c = canHoRepo.findById(r.canHoId())
                .orElseThrow(() -> ApiException.notFound("Không tìm thấy căn hộ #" + r.canHoId()));
        if (taiKhoanRepo.existsByCanHoId(c.getId())) {
            throw ApiException.conflict("Căn hộ " + c.getSoCan() + " đã có tài khoản (mỗi căn hộ chỉ một tài khoản)");
        }
        if (taiKhoanRepo.existsByTenDangNhap(c.getSoCan())) {
            throw ApiException.conflict("Tên đăng nhập " + c.getSoCan() + " đã tồn tại");
        }
        CuDan head = cuTruRepo.findActiveByCanHo(c.getId()).stream().filter(CuTru::isLaChuHo)
                .map(CuTru::getCuDan).findFirst()
                .orElseThrow(() -> ApiException.conflict("Căn hộ " + c.getSoCan()
                        + " chưa có chủ hộ đang cư trú — hãy đăng ký chủ hộ trước khi cấp tài khoản"));
        if (taiKhoanRepo.existsByCuDanId(head.getId())) {
            throw ApiException.conflict("Chủ hộ " + head.getHoTen() + " đã gắn với một tài khoản khác");
        }
        String temp = PasswordGenerator.temporary();
        TaiKhoan tk = new TaiKhoan();
        tk.setTenDangNhap(c.getSoCan());
        tk.setMatKhauHash(passwordEncoder.encode(temp));
        tk.setHoTen(head.getHoTen());
        tk.setEmail(head.getEmail());
        tk.setVaiTro(TaiKhoan.VaiTro.RESIDENT);
        tk.setCuDan(head);
        tk.setCanHo(c);
        tk.setMustChangePassword(true);
        tk = taiKhoanRepo.save(tk);
        if (c.getTrangThai() == CanHo.TrangThai.TRONG) {
            c.setTrangThai(CanHo.TrangThai.DANG_O);
        }
        return new CapTaiKhoanKetQua(toAccountRes(tk), temp);
    }

    /** Cấp lại mật khẩu tạm cho tài khoản cư dân (quên mật khẩu) / reset to a new one-time temporary password. */
    @Transactional
    public CapTaiKhoanKetQua resetAccountPassword(Long id) {
        TaiKhoan tk = taiKhoanRepo.findById(id).orElseThrow(() -> ApiException.notFound("Không tìm thấy tài khoản #" + id));
        if (tk.getVaiTro() != TaiKhoan.VaiTro.RESIDENT) {
            throw ApiException.badRequest("Chỉ cấp lại mật khẩu cho tài khoản cư dân");
        }
        String temp = PasswordGenerator.temporary();
        tk.setMatKhauHash(passwordEncoder.encode(temp));
        tk.setMustChangePassword(true);
        return new CapTaiKhoanKetQua(toAccountRes(tk), temp);
    }
}
