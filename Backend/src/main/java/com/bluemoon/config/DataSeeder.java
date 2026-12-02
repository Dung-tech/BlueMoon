package com.bluemoon.config;

import com.bluemoon.domain.*;
import com.bluemoon.dto.Requests.DongGopRequest;
import com.bluemoon.dto.Requests.ThanhToanRequest;
import com.bluemoon.dto.Responses.ThanhToanRes;
import com.bluemoon.repository.*;
import com.bluemoon.service.BillingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Nạp dữ liệu mẫu khi CSDL trống (mật khẩu băm bằng PasswordEncoder nên luôn hợp lệ).
 * Seeds realistic demo data on an empty database; passwords are hashed with PasswordEncoder.
 *
 * Tài khoản demo / demo accounts: admin / Admin@123; cư dân đăng nhập bằng số căn: 1205 / Cudan@123 (Nguyễn Văn An), 603 / Cudan@123
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final String[] HO = {"Nguyễn", "Trần", "Lê", "Phạm", "Hoàng", "Vũ", "Đặng", "Bùi", "Đỗ", "Ngô", "Dương", "Lý"};
    private static final String[] DEM_NAM = {"Văn", "Minh", "Quang", "Đức", "Hữu", "Thành"};
    private static final String[] DEM_NU = {"Thị", "Thu", "Ngọc", "Thanh", "Mai", "Phương"};
    private static final String[] TEN_NAM = {"Hùng", "Dũng", "Tuấn", "Long", "Nam", "Khánh", "Phúc", "Bình", "Sơn", "Hải", "Trung", "Kiên"};
    private static final String[] TEN_NU = {"Lan", "Hương", "Linh", "Trang", "Hà", "Ngân", "Thảo", "Yến", "Vy", "Hạnh", "Nhung", "Chi"};
    private static final String[] NGHE = {"Kỹ sư phần mềm", "Giáo viên", "Bác sĩ", "Kế toán", "Kinh doanh", "Nhân viên ngân hàng", "Kiến trúc sư", "Công chức"};
    private static final String[] QUE = {"Hà Nội", "Nam Định", "Thái Bình", "Hải Phòng", "Nghệ An", "Thanh Hóa", "Bắc Ninh", "Hưng Yên"};
    private static final String[] HANG_XE_MAY = {"Honda Vision", "Honda SH", "Yamaha Exciter", "Honda Wave", "VinFast Evo"};
    private static final String[] HANG_O_TO = {"Toyota Vios", "Mazda CX-5", "VinFast VF8", "Hyundai Accent", "Kia Seltos"};
    private static final String[] MAU = {"Đen", "Trắng", "Đỏ", "Xanh", "Bạc", "Xám"};

    private final boolean enabled;
    private final TaiKhoanRepository taiKhoanRepo;
    private final CanHoRepository canHoRepo;
    private final CuDanRepository cuDanRepo;
    private final CuTruRepository cuTruRepo;
    private final DangKyXeRepository xeRepo;
    private final KhoanThuRepository khoanThuRepo;
    private final DotThuRepository dotThuRepo;
    private final ChiSoTienIchRepository chiSoRepo;
    private final HoaDonRepository hoaDonRepo;
    private final ThanhToanRepository thanhToanRepo;
    private final ThongBaoRepository thongBaoRepo;
    private final PhanAnhRepository phanAnhRepo;
    private final NoiQuyRepository noiQuyRepo;
    private final YeuCauXeRepository yeuCauXeRepo;
    private final BillingService billingService;
    private final PasswordEncoder passwordEncoder;

    public DataSeeder(@Value("${app.seed.enabled:true}") boolean enabled, TaiKhoanRepository taiKhoanRepo,
                      CanHoRepository canHoRepo, CuDanRepository cuDanRepo, CuTruRepository cuTruRepo,
                      DangKyXeRepository xeRepo, KhoanThuRepository khoanThuRepo, DotThuRepository dotThuRepo,
                      ChiSoTienIchRepository chiSoRepo, HoaDonRepository hoaDonRepo,
                      ThanhToanRepository thanhToanRepo, ThongBaoRepository thongBaoRepo,
                      PhanAnhRepository phanAnhRepo, NoiQuyRepository noiQuyRepo, YeuCauXeRepository yeuCauXeRepo,
                      BillingService billingService,
                      PasswordEncoder passwordEncoder) {
        this.enabled = enabled;
        this.taiKhoanRepo = taiKhoanRepo;
        this.canHoRepo = canHoRepo;
        this.cuDanRepo = cuDanRepo;
        this.cuTruRepo = cuTruRepo;
        this.xeRepo = xeRepo;
        this.khoanThuRepo = khoanThuRepo;
        this.dotThuRepo = dotThuRepo;
        this.chiSoRepo = chiSoRepo;
        this.hoaDonRepo = hoaDonRepo;
        this.thanhToanRepo = thanhToanRepo;
        this.thongBaoRepo = thongBaoRepo;
        this.phanAnhRepo = phanAnhRepo;
        this.noiQuyRepo = noiQuyRepo;
        this.yeuCauXeRepo = yeuCauXeRepo;
        this.billingService = billingService;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!enabled || taiKhoanRepo.count() > 0) {
            return;
        }
        log.info("BlueMoon: CSDL trống, đang nạp dữ liệu mẫu / seeding demo data...");
        Random rnd = new Random(2026);

        TaiKhoan admin = account("admin", "Admin@123", "Ban Quản Trị BlueMoon", "bqt@bluemoon.vn", TaiKhoan.VaiTro.ADMIN, null, null);

        // 1) 30 tầng / 30 floors
        List<CanHo> households = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            unit(String.format("K%02d", i), 1, 30 + i * 2, CanHo.LoaiCan.KIOT,
                    i <= 5 ? CanHo.TrangThai.CHO_THUE : CanHo.TrangThai.TRONG, i <= 5 ? "Ki-ốt kinh doanh" : null);
        }
        String[] dichVu = {"Phòng gym", "Nhà trẻ", "Phòng kỹ thuật"};
        for (int f = 2; f <= 5; f++) {
            for (int i = 1; i <= 3; i++) {
                boolean rented = f == 2 && i <= 2;
                unit("DV" + f + "0" + i, f, 150, CanHo.LoaiCan.DICH_VU,
                        rented ? CanHo.TrangThai.CHO_THUE : CanHo.TrangThai.TRONG, f == 2 ? dichVu[i - 1] : "Khu dịch vụ / kỹ thuật");
            }
        }
        int[] areas = {0, 110, 85, 75, 62, 62, 75, 85, 110};
        for (int f = 6; f <= 29; f++) {
            int hhIndex = (f * 3) % 8 + 1;
            for (int i = 1; i <= 8; i++) {
                boolean isHh = i == hhIndex;
                CanHo.TrangThai st = !isHh ? CanHo.TrangThai.TRONG
                        : (f % 5 == 0 ? CanHo.TrangThai.CHO_THUE : CanHo.TrangThai.DANG_O);
                CanHo c = unit(f + "0" + i, f, areas[i], CanHo.LoaiCan.CAN_HO, st, null);
                if (isHh) households.add(c);
            }
        }
        CanHo ph1 = unit("PH3001", 30, 280, CanHo.LoaiCan.PENTHOUSE, CanHo.TrangThai.DANG_O, "Penthouse");
        unit("PH3002", 30, 260, CanHo.LoaiCan.PENTHOUSE, CanHo.TrangThai.TRONG, "Penthouse");
        households.add(ph1);

        // 2) Cư dân & cư trú / residents & residency
        TaiKhoan cuDan1 = null;
        TaiKhoan cuDan2 = null;
        Map<Long, CuDan> headByUnit = new HashMap<>();
        Map<Long, TaiKhoan> accountByUnit = new HashMap<>();
        int cccdSeq = 1;
        int plateSeq = 1;
        for (int h = 0; h < households.size(); h++) {
            CanHo c = households.get(h);
            boolean rented = c.getTrangThai() == CanHo.TrangThai.CHO_THUE;
            boolean isDemo = c.getSoCan().equals("1205");
            String ho = HO[h % HO.length];
            CuDan head = isDemo
                    ? person("Nguyễn Văn An", LocalDate.of(1985, 3, 12), CuDan.GioiTinh.NAM, cccdSeq++, "Kỹ sư phần mềm", "Hà Nội")
                    : person(ho + " " + DEM_NAM[rnd.nextInt(DEM_NAM.length)] + " " + TEN_NAM[rnd.nextInt(TEN_NAM.length)],
                    LocalDate.of(1970 + rnd.nextInt(25), 1 + rnd.nextInt(12), 1 + rnd.nextInt(28)), CuDan.GioiTinh.NAM,
                    cccdSeq++, NGHE[rnd.nextInt(NGHE.length)], QUE[rnd.nextInt(QUE.length)]);
            LocalDate moveIn = LocalDate.of(2023, 6 + h % 6, 1 + h % 27);
            CuTru.LoaiCuTru loai = rented ? CuTru.LoaiCuTru.TAM_TRU : CuTru.LoaiCuTru.THUONG_TRU;
            residency(head, c, true, CuTru.QuanHe.CHU_HO, loai, moveIn);
            headByUnit.put(c.getId(), head);

            CuDan spouse = person(isDemo ? "Trần Thị Bình" : HO[(h + 3) % HO.length] + " " + DEM_NU[rnd.nextInt(DEM_NU.length)] + " " + TEN_NU[rnd.nextInt(TEN_NU.length)],
                    head.getNgaySinh().plusYears(2), CuDan.GioiTinh.NU, cccdSeq++, NGHE[rnd.nextInt(NGHE.length)], head.getQueQuan());
            residency(spouse, c, false, CuTru.QuanHe.VO_CHONG, loai, moveIn);

            int children = isDemo ? 1 : rnd.nextInt(3);
            for (int k = 0; k < children; k++) {
                boolean male = rnd.nextBoolean();
                String name = isDemo ? "Nguyễn Minh Khôi" : ho + " " + (male ? DEM_NAM[rnd.nextInt(DEM_NAM.length)] + " " + TEN_NAM[rnd.nextInt(TEN_NAM.length)]
                        : DEM_NU[rnd.nextInt(DEM_NU.length)] + " " + TEN_NU[rnd.nextInt(TEN_NU.length)]);
                CuDan child = person(name, LocalDate.of(2008 + rnd.nextInt(14), 1 + rnd.nextInt(12), 1 + rnd.nextInt(28)),
                        male ? CuDan.GioiTinh.NAM : CuDan.GioiTinh.NU, null, "Học sinh", head.getQueQuan());
                // Một số con đi học xa -> tạm vắng / some children study away -> temporarily absent
                CuTru.LoaiCuTru childType = (!isDemo && h % 7 == 3 && k == 0) ? CuTru.LoaiCuTru.TAM_VANG : loai;
                residency(child, c, false, CuTru.QuanHe.CON, childType, moveIn);
            }

            // Phương tiện / vehicles
            int motos = isDemo ? 2 : 1 + rnd.nextInt(2);
            for (int m = 0; m < motos; m++) {
                vehicle(c, m == 0 ? head : spouse, String.format("29B1-%03d.%02d", 100 + plateSeq, plateSeq % 100),
                        DangKyXe.LoaiXe.XE_MAY, HANG_XE_MAY[rnd.nextInt(HANG_XE_MAY.length)], MAU[rnd.nextInt(MAU.length)], moveIn);
                plateSeq++;
            }
            if (isDemo || h % 3 == 0) {
                vehicle(c, head, String.format("30H-%03d.%02d", 500 + plateSeq, plateSeq % 100), DangKyXe.LoaiXe.O_TO,
                        HANG_O_TO[rnd.nextInt(HANG_O_TO.length)], MAU[rnd.nextInt(MAU.length)], moveIn);
                plateSeq++;
            }

            if (isDemo) {
                // Tên đăng nhập = số căn / username = apartment code
                cuDan1 = account(c.getSoCan(), "Cudan@123", head.getHoTen(), "an.nguyen@example.com", TaiKhoan.VaiTro.RESIDENT, head, c);
                accountByUnit.put(c.getId(), cuDan1);
            } else if (cuDan2 == null && !rented) {
                cuDan2 = account(c.getSoCan(), "Cudan@123", head.getHoTen(), null, TaiKhoan.VaiTro.RESIDENT, head, c);
                accountByUnit.put(c.getId(), cuDan2);
            }
        }

        // 3) Khoản thu theo đề / fee catalog per the brief
        fee("PHI_DICH_VU", "Phí dịch vụ chung cư", KhoanThu.Loai.DICH_VU, KhoanThu.CachTinh.THEO_M2, 5000, "đ/m²/tháng", true,
                "Bắt buộc, theo diện tích (khung 2.500–16.500 đ/m²/tháng)");
        fee("PHI_QUAN_LY", "Phí quản lý chung cư", KhoanThu.Loai.QUAN_LY, KhoanThu.CachTinh.THEO_M2, 7000, "đ/m²/tháng", true,
                "Bắt buộc, theo diện tích (từ 7.000 đ/m²/tháng)");
        fee("GUI_XE_MAY", "Phí gửi xe máy", KhoanThu.Loai.GUI_XE, KhoanThu.CachTinh.THEO_XE, 70000, "đ/xe/tháng", true, "V2");
        fee("GUI_O_TO", "Phí gửi ô tô", KhoanThu.Loai.GUI_XE, KhoanThu.CachTinh.THEO_XE, 1200000, "đ/xe/tháng", true, "V2");
        fee("TIEN_DIEN", "Tiền điện (thu hộ)", KhoanThu.Loai.DIEN, KhoanThu.CachTinh.THEO_CHI_SO, 3500, "đ/kWh", true, "Thu hộ EVN theo chỉ số");
        fee("TIEN_NUOC", "Tiền nước (thu hộ)", KhoanThu.Loai.NUOC, KhoanThu.CachTinh.THEO_CHI_SO, 15000, "đ/m³", true, "Thu hộ nhà máy nước");
        fee("INTERNET", "Internet (thu hộ)", KhoanThu.Loai.INTERNET, KhoanThu.CachTinh.THEO_CHI_SO, 200000, "đ/tháng", true, "Thu hộ nhà mạng");
        fee("QUY_VI_NGUOI_NGHEO", "Quỹ vì người nghèo", KhoanThu.Loai.DONG_GOP, KhoanThu.CachTinh.TU_NGUYEN, 100000, "đ/hộ", false,
                "Đóng góp tự nguyện theo đợt");

        // 4) Đợt thu / periods
        DotThu t10 = period("T10-2026", "Phí tháng 10/2026", DotThu.Loai.HANG_THANG, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 10));
        DotThu t11 = period("T11-2026", "Phí tháng 11/2026", DotThu.Loai.HANG_THANG, LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 10));
        DotThu dg = period("DG-NGHEO-2026", "Quỹ vì người nghèo 2026", DotThu.Loai.DONG_GOP, LocalDate.of(2026, 11, 15), LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 31));

        // 5) Chỉ số tiện ích / utility readings
        for (CanHo c : households) {
            int dienStart = 1000 + rnd.nextInt(4000);
            int nuocStart = 100 + rnd.nextInt(400);
            int dien10 = dienStart + 150 + rnd.nextInt(250);
            int nuoc10 = nuocStart + 8 + rnd.nextInt(15);
            reading(c, t10, ChiSoTienIch.Loai.DIEN, dienStart, dien10, "EVN-T10-" + c.getSoCan());
            reading(c, t10, ChiSoTienIch.Loai.NUOC, nuocStart, nuoc10, "NUOC-T10-" + c.getSoCan());
            reading(c, t10, ChiSoTienIch.Loai.INTERNET, 0, 0, "VNPT-T10-" + c.getSoCan());
            reading(c, t11, ChiSoTienIch.Loai.DIEN, dien10, dien10 + 140 + rnd.nextInt(240), "EVN-T11-" + c.getSoCan());
            reading(c, t11, ChiSoTienIch.Loai.NUOC, nuoc10, nuoc10 + 8 + rnd.nextInt(15), "NUOC-T11-" + c.getSoCan());
            reading(c, t11, ChiSoTienIch.Loai.INTERNET, 0, 0, "VNPT-T11-" + c.getSoCan());
        }

        // 6) Hóa đơn + thanh toán / invoices + payments
        billingService.generateInvoices(t10.getId());
        billingService.generateInvoices(t11.getId());
        int n = 0;
        for (HoaDon h : hoaDonRepo.search(t10.getId(), null, null)) {
            n++;
            if (n % 9 == 0) continue;                      // vài hộ chưa nộp / a few unpaid
            BigDecimal amount = n % 7 == 0 ? h.getTongTien().divide(BigDecimal.valueOf(2)) : h.getTongTien();
            pay(admin, h, amount, n % 2 == 0 ? ThanhToan.PhuongThuc.CHUYEN_KHOAN : ThanhToan.PhuongThuc.TIEN_MAT,
                    LocalDateTime.of(2026, 11, 1 + n % 9, 2 + n % 8, 15));
        }
        n = 0;
        for (HoaDon h : hoaDonRepo.search(t11.getId(), null, null)) {
            n++;
            if (h.getCanHo().getSoCan().equals("1205") || n % 3 != 0) continue;
            BigDecimal amount = n % 2 == 0 ? h.getTongTien() : h.getTongTien().divide(BigDecimal.valueOf(2));
            pay(admin, h, amount, ThanhToan.PhuongThuc.QR, LocalDateTime.of(2026, 11, 25 + n % 5, 3, 30));
        }
        // Quỹ vì người nghèo: tự nguyện, không lập hóa đơn hàng loạt — vài hộ đã đóng góp (có hộ đóng nhiều lần)
        // Voluntary fund: not bulk-billed — a few households have contributed (some more than once)
        long[] amounts = {50_000, 100_000, 200_000, 20_000};
        for (int i = 0; i < households.size(); i++) {
            CanHo c = households.get(i);
            boolean demo = c.getSoCan().equals("1205");
            if (i % 4 != 0 && !demo) continue;
            int times = demo ? 2 : (i % 8 == 0 ? 2 : 1);
            for (int k = 0; k < times; k++) {
                long amount = demo ? (k == 0 ? 50_000 : 30_000) : amounts[(i / 4 + k) % amounts.length];
                var res = billingService.contribute(dg.getId(), c.getId(), new DongGopRequest(BigDecimal.valueOf(amount),
                        (i + k) % 2 == 0 ? ThanhToan.PhuongThuc.QR : ThanhToan.PhuongThuc.CHUYEN_KHOAN),
                        accountByUnit.get(c.getId()), LocalDateTime.of(2026, 11, 18 + (i + k) % 10, 8 + (i + k) % 9, 10 + k));
                ThanhToan tt = thanhToanRepo.findById(res.thanhToan().id()).orElseThrow();
                tt.setNguoiNop(headByUnit.get(c.getId()).getHoTen());
            }
        }
        t10.setTrangThai(DotThu.TrangThai.DONG);

        if (noiQuyRepo.count() == 0) {
            NoiQuy rule = new NoiQuy();
            rule.setTieuDe("Nội quy tòa nhà BlueMoon");
            rule.setNoiDung("Nội dung nội quy chung của tòa nhà sẽ được Ban quản trị cập nhật.");
            rule.setThuTu(1);
            noiQuyRepo.save(rule);
        }

        // 7) Thông báo & phản ánh / notifications & feedback
        CanHo demoUnit = canHoRepo.findBySoCan("1205").orElseThrow();
        notify(admin, "Thông báo thu phí tháng 11/2026", "Ban quản trị đã lập hóa đơn tháng 11/2026. Hạn nộp: 10/12/2026. Cư dân có thể thanh toán tiền mặt tại văn phòng BQT hoặc chuyển khoản.", ThongBao.Loai.THU_PHI, null);
        notify(admin, "Lịch bảo trì thang máy", "Thang máy số 2 bảo trì từ 08:00 đến 11:00 ngày 05/12/2026. Mong cư dân thông cảm.", ThongBao.Loai.CHUNG, null);
        notify(admin, "Phát động Quỹ vì người nghèo 2026", "Ban quản trị phối hợp tổ dân phố phát động đóng góp tự nguyện Quỹ vì người nghèo đến hết 31/12/2026.", ThongBao.Loai.SU_KIEN, null);
        notify(admin, "Diễn tập phòng cháy chữa cháy", "Diễn tập PCCC toàn tòa nhà lúc 15:00 ngày 12/12/2026. Cư dân vui lòng làm theo hướng dẫn của bảo vệ.", ThongBao.Loai.KHAN_CAP, null);
        notify(admin, "Nhắc nộp phí căn 1205", "Căn hộ 1205 chưa thanh toán hóa đơn tháng 11/2026. Vui lòng hoàn tất trước 10/12/2026.", ThongBao.Loai.THU_PHI, demoUnit);

        feedback(cuDan1, demoUnit, "Đèn hành lang tầng 12 bị hỏng", "Đèn hành lang gần thang máy tầng 12 không sáng từ tối qua.", PhanAnh.DanhMuc.KY_THUAT, PhanAnh.TrangThai.DANG_XU_LY, "Kỹ thuật sẽ thay đèn trong hôm nay.");
        feedback(cuDan1, demoUnit, "Đề nghị thêm thùng rác phân loại", "Đề nghị BQT bố trí thùng rác phân loại tại sảnh tầng 12.", PhanAnh.DanhMuc.VE_SINH, PhanAnh.TrangThai.MOI, null);
        if (cuDan2 != null) {
            CanHo c2 = cuTruRepo.findActiveByCuDan(cuDan2.getCuDan().getId()).get(0).getCanHo();
            feedback(cuDan2, c2, "Xe lạ đỗ chỗ của căn hộ", "Có xe ô tô lạ đỗ vào chỗ đã đăng ký tại hầm B1.", PhanAnh.DanhMuc.AN_NINH, PhanAnh.TrangThai.DA_XU_LY, "Bảo vệ đã xử lý và nhắc nhở chủ xe.");
            vehicleRequest(cuDan2, c2, YeuCauXe.Loai.DANG_KY_MOI, "51K-888.88", DangKyXe.LoaiXe.O_TO, "Mazda CX-5", "Trắng");
        }
        vehicleRequest(cuDan1, demoUnit, YeuCauXe.Loai.DANG_KY_MOI, "29A-777.77", DangKyXe.LoaiXe.XE_MAY, "Honda SH", "Đen");
        log.info("BlueMoon: đã nạp {} căn hộ, {} cư dân, {} hóa đơn, {} thanh toán",
                canHoRepo.count(), cuDanRepo.count(), hoaDonRepo.count(), thanhToanRepo.count());
    }

    private TaiKhoan account(String user, String rawPassword, String hoTen, String email, TaiKhoan.VaiTro role, CuDan cuDan,
                             CanHo canHo) {
        TaiKhoan t = new TaiKhoan();
        t.setTenDangNhap(user);
        t.setMatKhauHash(passwordEncoder.encode(rawPassword));
        t.setHoTen(hoTen);
        t.setEmail(email);
        t.setVaiTro(role);
        t.setCuDan(cuDan);
        t.setCanHo(canHo);
        return taiKhoanRepo.save(t);
    }

    private CanHo unit(String soCan, int tang, double dienTich, CanHo.LoaiCan loai, CanHo.TrangThai st, String note) {
        CanHo c = new CanHo();
        c.setSoCan(soCan);
        c.setTang(tang);
        c.setDienTich(BigDecimal.valueOf(dienTich).setScale(2));
        c.setLoaiCan(loai);
        c.setTrangThai(st);
        c.setGhiChu(note);
        return canHoRepo.save(c);
    }

    private CuDan person(String name, LocalDate dob, CuDan.GioiTinh g, Integer cccdSeq, String nghe, String que) {
        CuDan d = new CuDan();
        d.setHoTen(name);
        d.setNgaySinh(dob);
        d.setGioiTinh(g);
        if (cccdSeq != null) {
            d.setCccd(String.format("0012%08d", 85000000 + cccdSeq).substring(0, 12));
            d.setSoDienThoai(String.format("09%08d", 12340000 + cccdSeq * 37));
        }
        d.setNgheNghiep(nghe);
        d.setQueQuan(que);
        return cuDanRepo.save(d);
    }

    private void residency(CuDan d, CanHo c, boolean head, CuTru.QuanHe qh, CuTru.LoaiCuTru loai, LocalDate from) {
        CuTru t = new CuTru();
        t.setCuDan(d);
        t.setCanHo(c);
        t.setLaChuHo(head);
        t.setQuanHeChuHo(qh);
        t.setLoaiCuTru(loai);
        t.setTuNgay(from);
        t.setGhiChu(loai == CuTru.LoaiCuTru.TAM_VANG ? "Đi học xa" : null);
        cuTruRepo.save(t);
    }

    /** Yêu cầu đăng ký xe đang chờ duyệt (mẫu cho màn duyệt) / a pending request so the approval queue has demo data. */
    private void vehicleRequest(TaiKhoan sender, CanHo c, YeuCauXe.Loai loai, String plate, DangKyXe.LoaiXe loaiXe, String hang, String mau) {
        YeuCauXe y = new YeuCauXe();
        y.setCanHo(c);
        y.setLoaiYeuCau(loai);
        y.setBienSo(plate);
        y.setLoaiXe(loaiXe);
        y.setHangXe(hang);
        y.setMauXe(mau);
        y.setNguoiGuiId(sender.getId());
        y.setNguoiGui(sender.getHoTen());
        yeuCauXeRepo.save(y);
    }

    private void vehicle(CanHo c, CuDan owner, String plate, DangKyXe.LoaiXe loai, String hang, String mau, LocalDate from) {
        DangKyXe x = new DangKyXe();
        x.setCanHo(c);
        x.setCuDan(owner);
        x.setBienSo(plate);
        x.setLoaiXe(loai);
        x.setHangXe(hang);
        x.setMauXe(mau);
        x.setTuNgay(from);
        xeRepo.save(x);
    }

    private void fee(String ma, String ten, KhoanThu.Loai loai, KhoanThu.CachTinh ct, long donGia, String donVi, boolean batBuoc, String moTa) {
        KhoanThu k = new KhoanThu();
        k.setMa(ma);
        k.setTen(ten);
        k.setLoai(loai);
        k.setCachTinh(ct);
        k.setDonGia(BigDecimal.valueOf(donGia).setScale(2));
        k.setDonVi(donVi);
        k.setBatBuoc(batBuoc);
        k.setMoTa(moTa);
        khoanThuRepo.save(k);
    }

    private DotThu period(String ma, String ten, DotThu.Loai loai, LocalDate from, LocalDate to, LocalDate due) {
        DotThu d = new DotThu();
        d.setMaDot(ma);
        d.setTen(ten);
        d.setLoai(loai);
        d.setTuNgay(from);
        d.setDenNgay(to);
        d.setHanNop(due);
        d.setTrangThai(DotThu.TrangThai.MO);
        return dotThuRepo.save(d);
    }

    private void reading(CanHo c, DotThu dot, ChiSoTienIch.Loai loai, int cu, int moi, String maNcc) {
        ChiSoTienIch r = new ChiSoTienIch();
        r.setCanHo(c);
        r.setDotThu(dot);
        r.setLoai(loai);
        r.setChiSoCu(BigDecimal.valueOf(cu).setScale(2));
        r.setChiSoMoi(BigDecimal.valueOf(moi).setScale(2));
        BigDecimal unitPrice = switch (loai) {
            case DIEN -> BigDecimal.valueOf(3500);
            case NUOC -> BigDecimal.valueOf(15000);
            case INTERNET -> BigDecimal.valueOf(200000);
        };
        BigDecimal qty = loai == ChiSoTienIch.Loai.INTERNET ? BigDecimal.ONE : BigDecimal.valueOf(moi - cu);
        r.setSoTien(qty.multiply(unitPrice).setScale(2));
        r.setMaHoaDonNcc(maNcc);
        chiSoRepo.save(r);
    }

    private void pay(TaiKhoan admin, HoaDon h, BigDecimal amount, ThanhToan.PhuongThuc pt, LocalDateTime when) {
        ThanhToanRes res = billingService.recordPayment(new ThanhToanRequest(h.getId(), amount, pt,
                pt == ThanhToan.PhuongThuc.TIEN_MAT ? null : "GD" + h.getId() + "-" + when.toLocalDate(), null, "Dữ liệu mẫu"), admin.getId());
        thanhToanRepo.findById(res.id()).ifPresent(t -> t.setThoiDiem(when));
    }

    private void notify(TaiKhoan admin, String title, String body, ThongBao.Loai loai, CanHo c) {
        ThongBao t = new ThongBao();
        t.setTieuDe(title);
        t.setNoiDung(body);
        t.setLoai(loai);
        t.setCanHo(c);
        t.setNguoiTao(admin);
        thongBaoRepo.save(t);
    }

    private void feedback(TaiKhoan user, CanHo c, String title, String body, PhanAnh.DanhMuc dm, PhanAnh.TrangThai st, String reply) {
        PhanAnh p = new PhanAnh();
        p.setTieuDe(title);
        p.setNoiDung(body);
        p.setDanhMuc(dm);
        p.setTrangThai(st);
        p.setPhanHoi(reply);
        p.setCanHo(c);
        p.setNguoiGui(user);
        p.setTenNguoiGui(user.getHoTen());
        p.setSoCanGui(c.getSoCan());
        String lower = title.toLowerCase();
        p.setViTri(lower.contains("hành lang") ? PhanAnh.ViTri.HANH_LANG : lower.contains("xe") ? PhanAnh.ViTri.HAM_XE : PhanAnh.ViTri.SANH_CHUNG);
        phanAnhRepo.save(p);
    }
}
