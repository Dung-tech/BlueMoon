package com.bluemoon;

import com.bluemoon.domain.CanHo;
import com.bluemoon.domain.ChuyenDi;
import com.bluemoon.domain.CuDan;
import com.bluemoon.domain.CuTru;
import com.bluemoon.domain.HoaDon;
import com.bluemoon.domain.YeuCauXe;
import com.bluemoon.dto.Requests.CuDanRequest;
import com.bluemoon.dto.Requests.CuTruRequest;
import com.bluemoon.repository.*;
import com.bluemoon.security.AppUser;
import com.bluemoon.service.PeopleService;
import com.bluemoon.service.VehicleRequestService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Chuyển đi theo phương án kết hợp: kiểm tra công nợ, kết thúc cư trú/xe, xóa tài khoản, giữ chứng từ + ảnh chụp tên chủ hộ,
 * nhật ký kiểm toán, ẩn danh (hết hạn lưu trữ / yêu cầu NĐ 13) và phân quyền.
 * Hybrid move-out: debt gate, end residencies / vehicles, remove login, keep vouchers with a head-name snapshot, audit log,
 * anonymisation (retention expiry / Decree 13 request) and RBAC.
 */
class MoveOutApiTest extends ApiTestBase {
    static final String NOTE = "Đã thông báo chủ hộ, thanh toán ngoài hệ thống";

    @Autowired CanHoRepository canHoRepo;
    @Autowired TaiKhoanRepository taiKhoanRepo;
    @Autowired CuTruRepository cuTruRepo;
    @Autowired CuDanRepository cuDanRepo;
    @Autowired DangKyXeRepository xeRepo;
    @Autowired HoaDonRepository hoaDonRepo;
    @Autowired YeuCauXeRepository yeuCauRepo;
    @Autowired ChuyenDiRepository chuyenDiRepo;
    @Autowired PeopleService people;
    @Autowired VehicleRequestService vehicleRequests;

    Long apt(String soCan) {
        return canHoRepo.findBySoCan(soCan).orElseThrow().getId();
    }

    JsonNode moveOut(String adminToken, Long canHoId, Object body, int expected) throws Exception {
        return om.readTree(mvc.perform(auth(post("/api/admin/apartments/" + canHoId + "/move-out"), adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(body)))
                .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }

    Map<String, Object> confirmed() {
        return Map.of("baoLuuNo", true, "ghiChuNo", NOTE);
    }

    @Test
    void checklistShowsDebtAndMoveOutIsBlockedUntilConfirmed() throws Exception {
        String admin = admin();
        Long id = apt("1205");
        JsonNode check = body(mvc.perform(auth(get("/api/admin/apartments/" + id + "/move-out-check"), admin))
                .andExpect(status().isOk()));
        assertThat(check.get("noConLai").asDouble()).isGreaterThan(0);
        assertThat(check.get("soHoaDonNo").asInt()).isGreaterThan(0);
        assertThat(check.get("coTaiKhoan").asBoolean()).isTrue();
        assertThat(check.get("tenDangNhap").asText()).isEqualTo("1205");
        assertThat(check.get("tenChuHo").asText()).isEqualTo("Nguyễn Văn An");
        assertThat(check.get("soCuTruDangO").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(check.get("soXeDangDangKy").asInt()).isGreaterThanOrEqualTo(1);

        // còn nợ mà không xác nhận -> 409, không thay đổi gì
        mvc.perform(auth(post("/api/admin/apartments/" + id + "/move-out"), admin).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("còn nợ")));
        mvc.perform(auth(post("/api/admin/apartments/" + id + "/move-out"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("baoLuuNo", true, "ghiChuNo", "abc"))))
                .andExpect(status().isConflict());
        assertThat(taiKhoanRepo.existsByCanHoId(id)).isTrue();
        assertThat(cuTruRepo.findActiveByCanHo(id)).isNotEmpty();

        JsonNode res = moveOut(admin, id, confirmed(), 201);
        assertThat(res.get("xacNhanNo").asText()).isEqualTo("BAO_LUU_NO");
        assertThat(res.get("taiKhoanDaXoa").asText()).isEqualTo("1205");
        assertThat(res.get("soCuTruKetThuc").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(res.get("soXeKetThuc").asInt()).isGreaterThanOrEqualTo(1);
        assertThat(LocalDate.parse(res.get("hanLuuTru").asText())).isEqualTo(LocalDate.now().plusYears(10));
        sync();

        // hậu quả: căn trống, không còn cư trú / xe, tài khoản bị xóa (đăng nhập thất bại)
        assertThat(canHoRepo.findById(id).orElseThrow().getTrangThai()).isEqualTo(CanHo.TrangThai.TRONG);
        assertThat(cuTruRepo.findActiveByCanHo(id)).isEmpty();
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isZero();
        assertThat(taiKhoanRepo.findByTenDangNhap("1205")).isEmpty();
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "1205", "password", "Cudan@123"))))
                .andExpect(status().isUnauthorized());

        // chứng từ được GIỮ, gắn với căn hộ kèm tên chủ hộ; phản ánh vẫn đọc được qua ảnh chụp tên
        List<HoaDon> invoices = hoaDonRepo.search(null, null, id);
        assertThat(invoices).isNotEmpty().allSatisfy(h -> assertThat(h.getTenChuHo()).isEqualTo("Nguyễn Văn An"));
        JsonNode feedback = body(mvc.perform(auth(get("/api/admin/feedback"), admin)).andExpect(status().isOk()));
        boolean found = false;
        for (JsonNode f : feedback) {
            if ("1205".equals(f.path("soCan").asText())) {
                found = true;
                assertThat(f.get("nguoiGui").asText()).isEqualTo("Nguyễn Văn An");
            }
        }
        assertThat(found).isTrue();

        // nhật ký kiểm toán + hồ sơ chuyển đi
        JsonNode log = body(mvc.perform(auth(get("/api/admin/audit-log?canHoId=" + id), admin)).andExpect(status().isOk()));
        assertThat(log.get(0).get("hanhDong").asText()).isEqualTo("CHUYEN_DI");
        assertThat(log.get(0).get("nguoiThucHien").asText()).isNotBlank();
        mvc.perform(auth(get("/api/admin/move-outs?canHoId=" + id), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].daAnDanh").value(false));

        // không chuyển đi hai lần
        moveOut(admin, id, confirmed(), 409);

        // hộ mới vào ở: cấp lại tài khoản với đúng tên đăng nhập 1205
        Long head = people.createResident(new CuDanRequest("Trần Thị Mới", LocalDate.of(1990, 1, 1), null, "088888888888",
                null, null, null, null)).id();
        people.createResidency(new CuTruRequest(head, id, true, CuTru.QuanHe.CHU_HO, CuTru.LoaiCuTru.THUONG_TRU,
                LocalDate.now(), null, null));
        mvc.perform(auth(post("/api/admin/accounts"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("canHoId", id))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.taiKhoan.tenDangNhap").value("1205"));
    }

    @Test
    void moveOutWithoutDebtNeedsNoConfirmationAndRejectsPendingVehicleRequests() throws Exception {
        String admin = admin();
        Long id = apt("701");
        Long head = people.createResident(new CuDanRequest("Phạm Văn Sạch", LocalDate.of(1985, 3, 3), null, "099999999999",
                "0900000000", null, null, null)).id();
        people.createResidency(new CuTruRequest(head, id, true, CuTru.QuanHe.CHU_HO, CuTru.LoaiCuTru.THUONG_TRU,
                LocalDate.now().minusDays(30), null, null));
        var granted = people.createResidentAccount(new com.bluemoon.dto.Requests.CapTaiKhoanRequest(id));
        AppUser sender = new AppUser(granted.taiKhoan().id(), "701", "x", "RESIDENT", head, id, true, false);
        vehicleRequests.submit(id, sender, new VehicleRequestService.Form("DANG_KY_MOI", null, "29Z-000.01", "XE_MAY",
                null, null, null, null), null);
        JsonNode check = body(mvc.perform(auth(get("/api/admin/apartments/" + id + "/move-out-check"), admin)).andExpect(status().isOk()));
        assertThat(check.get("noConLai").asDouble()).isZero();
        assertThat(check.get("soYeuCauXeChoDuyet").asInt()).isEqualTo(1);

        JsonNode res = moveOut(admin, id, Map.of(), 201);
        assertThat(res.get("xacNhanNo").asText()).isEqualTo("KHONG_NO");
        assertThat(res.get("soYeuCauXeHuy").asInt()).isEqualTo(1);
        assertThat(res.get("taiKhoanDaXoa").asText()).isEqualTo("701");
        sync();
        YeuCauXe y = yeuCauRepo.search(id, null, null, org.springframework.data.domain.PageRequest.of(0, 5)).get(0);
        assertThat(y.getTrangThai()).isEqualTo(YeuCauXe.TrangThai.TU_CHOI);
        assertThat(y.getLyDoTuChoi()).isEqualTo("Căn hộ đã chuyển đi");
        assertThat(xeRepo.existsByBienSoAndDenNgayIsNull("29Z-000.01")).isFalse();
    }

    @Test
    void emptyApartmentCannotMoveOutAndResidentsAreForbidden() throws Exception {
        String admin = admin();
        Long empty = apt("602");
        moveOut(admin, empty, Map.of(), 409);
        String resident = resident("603");
        mvc.perform(auth(get("/api/admin/apartments/" + empty + "/move-out-check"), resident)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/admin/apartments/" + empty + "/move-out"), resident).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/admin/move-outs/1/anonymise"), resident).contentType(MediaType.APPLICATION_JSON)
                .content("{\"lyDo\":\"HET_THOI_HAN_LUU_TRU\"}")).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/admin/audit-log"), resident)).andExpect(status().isForbidden());
        mvc.perform(get("/api/admin/move-outs")).andExpect(status().isUnauthorized());
    }

    @Test
    void decree13RequestAnonymisesPersonalDataButKeepsVoucherNames() throws Exception {
        String admin = admin();
        Long id = apt("1205");
        Long headId = cuTruRepo.findActiveByCanHo(id).stream().filter(CuTru::isLaChuHo).findFirst().orElseThrow().getCuDan().getId();
        JsonNode res = moveOut(admin, id, confirmed(), 201);
        long moId = res.get("id").asLong();
        sync();

        // thiếu ghi chú yêu cầu -> 400; chưa hết hạn lưu trữ -> 409
        mvc.perform(auth(post("/api/admin/move-outs/" + moId + "/anonymise"), admin).contentType(MediaType.APPLICATION_JSON)
                .content("{\"lyDo\":\"YEU_CAU_NGHI_DINH_13\"}")).andExpect(status().isBadRequest());
        mvc.perform(auth(post("/api/admin/move-outs/" + moId + "/anonymise"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lyDo\":\"HET_THOI_HAN_LUU_TRU\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.message", containsString("Chưa hết thời hạn")));

        mvc.perform(auth(post("/api/admin/move-outs/" + moId + "/anonymise"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("lyDo", "YEU_CAU_NGHI_DINH_13", "ghiChu", "Chủ hộ gửi đơn yêu cầu xóa dữ liệu ngày 02/12/2026"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.daAnDanh").value(true))
                .andExpect(jsonPath("$.lyDoAnDanh").value("YEU_CAU_NGHI_DINH_13"));
        sync();
        CuDan head = cuDanRepo.findById(headId).orElseThrow();
        assertThat(head.getCccd()).isNull();
        assertThat(head.getSoDienThoai()).isNull();
        assertThat(head.getEmail()).isNull();
        assertThat(head.getHoTen()).startsWith("Cư dân đã ẩn danh");
        // chứng từ kế toán vẫn giữ tên chủ hộ đến hết hạn lưu trữ
        assertThat(hoaDonRepo.search(null, null, id)).isNotEmpty().allSatisfy(h -> assertThat(h.getTenChuHo()).isEqualTo("Nguyễn Văn An"));
        // phản ánh thì ẩn danh ngay
        JsonNode feedback = body(mvc.perform(auth(get("/api/admin/feedback"), admin)).andExpect(status().isOk()));
        for (JsonNode f : feedback) {
            if ("1205".equals(f.path("soCan").asText())) {
                assertThat(f.get("nguoiGui").asText()).isEqualTo("Cư dân đã ẩn danh");
            }
        }
        // không ẩn danh hai lần
        mvc.perform(auth(post("/api/admin/move-outs/" + moId + "/anonymise"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("lyDo", "YEU_CAU_NGHI_DINH_13", "ghiChu", "Lần hai")))).andExpect(status().isConflict());
        JsonNode log = body(mvc.perform(auth(get("/api/admin/audit-log?canHoId=" + id), admin)).andExpect(status().isOk()));
        assertThat(log.get(0).get("hanhDong").asText()).isEqualTo("AN_DANH");
    }

    @Test
    void anonymiseAfterRetentionExpiryAlsoScrubsVoucherNames() throws Exception {
        String admin = admin();
        Long id = apt("603");
        JsonNode res = moveOut(admin, id, confirmed(), 201);
        long moId = res.get("id").asLong();
        ChuyenDi cd = chuyenDiRepo.findById(moId).orElseThrow();
        cd.setHanLuuTru(LocalDate.now().minusDays(1)); // giả lập đã qua hạn lưu trữ / simulate an expired retention period
        sync();
        mvc.perform(auth(post("/api/admin/move-outs/" + moId + "/anonymise"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"lyDo\":\"HET_THOI_HAN_LUU_TRU\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.daAnDanh").value(true))
                .andExpect(jsonPath("$.daHetHanLuuTru").value(true));
        sync();
        assertThat(hoaDonRepo.search(null, null, id)).isNotEmpty()
                .allSatisfy(h -> assertThat(h.getTenChuHo()).isEqualTo("Chủ hộ đã ẩn danh"));
    }
}