package com.bluemoon;

import com.bluemoon.domain.ChiTietHoaDon;
import com.bluemoon.domain.DangKyXe;
import com.bluemoon.domain.KhoanThu;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.DangKyXeRepository;
import com.bluemoon.repository.HoaDonRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Yêu cầu xe của cư dân: chỉ có hiệu lực sau khi BQL duyệt; gia hạn bắt buộc có biểu mẫu; tính phí chỉ theo xe đã duyệt.
 * Resident vehicle requests: effective only after BQL approval; renewal needs a form file; billing counts approved vehicles only.
 */
class VehicleRequestApiTest extends ApiTestBase {
    static final byte[] PDF = "%PDF-1.4\n1 0 obj<<>>endobj\ntrailer<<>>\n%%EOF".getBytes(StandardCharsets.US_ASCII);
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};

    @Autowired CanHoRepository canHoRepo;
    @Autowired DangKyXeRepository xeRepo;
    @Autowired HoaDonRepository hoaDonRepo;

    Long apt(String soCan) {
        return canHoRepo.findBySoCan(soCan).orElseThrow().getId();
    }

    ResultActions request(String token, String url, MockMultipartFile file, String... kv) throws Exception {
        var b = multipart(url);
        if (file != null) b.file(file);
        for (int i = 0; i < kv.length; i += 2) b.param(kv[i], kv[i + 1]);
        return mvc.perform(auth(b, token));
    }

    JsonNode created(ResultActions r) throws Exception {
        return body(r.andExpect(status().isCreated()));
    }

    boolean hasError(JsonNode res, String field, String code) {
        for (JsonNode e : res.get("errors")) {
            if (field.equals(e.get("field").asText()) && code.equals(e.get("code").asText())) return true;
        }
        return false;
    }

    /** Lập hóa đơn một đợt mới rồi đọc số xe máy được tính phí của căn / invoice a fresh period and read the billed motorbike count. */
    BigDecimal billedMotorbikes(String admin, Long canHoId, String maDot) throws Exception {
        JsonNode dot = body(mvc.perform(auth(post("/api/admin/periods"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("maDot", maDot, "ten", "Phí " + maDot, "loai", "HANG_THANG", "tuNgay", "2027-01-01",
                        "denNgay", "2027-01-31", "hanNop", "2027-02-10")))).andExpect(status().isCreated()));
        mvc.perform(auth(post("/api/admin/invoices/generate"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("dotThuId", dot.get("id").asLong())))).andExpect(status().isOk());
        sync();
        var h = hoaDonRepo.findByCanHoIdAndDotThuId(canHoId, dot.get("id").asLong()).orElseThrow();
        return h.getChiTiet().stream()
                .filter(c -> c.getKhoanThu().getCachTinh() == KhoanThu.CachTinh.THEO_XE && !c.getKhoanThu().getMa().contains("O_TO"))
                .map(ChiTietHoaDon::getSoLuong).findFirst().orElse(BigDecimal.ZERO);
    }

    @Test
    void newRequestChangesNothingUntilApprovedAndBillingFollowsApprovedVehiclesOnly() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        Long id = apt("1205");
        long before = xeRepo.countByCanHoIdAndDenNgayIsNull(id);

        JsonNode req = created(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "DANG_KY_MOI",
                "bienSo", "29a 777.01", "loaiXe", "XE_MAY", "hangXe", "Honda Lead", "mauXe", "Đỏ"));
        assertThat(req.get("trangThai").asText()).isEqualTo("CHO_DUYET");
        assertThat(req.get("bienSo").asText()).isEqualTo("29A777.01");
        long requestId = req.get("id").asLong();
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isEqualTo(before);
        assertThat(xeRepo.existsByBienSoAndDenNgayIsNull("29A777.01")).isFalse();
        BigDecimal billedBefore = billedMotorbikes(admin, id, "T01-A");
        long motorbikes = xeRepo.search(id, true).stream().filter(x -> x.getLoaiXe() == DangKyXe.LoaiXe.XE_MAY).count();
        assertThat(billedBefore).isEqualByComparingTo(BigDecimal.valueOf(motorbikes)); // yêu cầu đang chờ chưa bị tính phí

        // cư dân thấy yêu cầu của mình; BQL thấy trong hàng đợi
        mvc.perform(auth(get("/api/resident/vehicle-requests"), r1205)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(requestId));
        mvc.perform(auth(get("/api/admin/vehicle-requests?trangThai=CHO_DUYET"), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + requestId + ")]").isNotEmpty());

        mvc.perform(auth(post("/api/admin/vehicle-requests/" + requestId + "/approve"), admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("DA_DUYET")).andExpect(jsonPath("$.nguoiDuyet").value("admin"));
        sync();
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isEqualTo(before + 1);
        assertThat(billedMotorbikes(admin, id, "T01-B")).isEqualByComparingTo(billedBefore.add(BigDecimal.ONE));
        // duyệt lần hai -> 409
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + requestId + "/approve"), admin)).andExpect(status().isConflict());
    }

    @Test
    void renewalRequiresAFormFileAndSetsExpiryWhenApproved() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        JsonNode vehicle = body(mvc.perform(auth(get("/api/resident/vehicles"), r1205)).andExpect(status().isOk())).get(0);
        String vid = vehicle.get("id").asText();

        // thiếu tệp -> 422 theo trường
        JsonNode noFile = body(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "GIA_HAN", "dangKyXeId", vid)
                .andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(noFile, "tep", "REQUIRED")).isTrue();
        // sai loại tệp / nội dung giả mạo -> 422
        JsonNode exe = body(request(r1205, "/api/resident/vehicle-requests", new MockMultipartFile("tep", "virus.exe", "application/octet-stream", PDF),
                "loaiYeuCau", "GIA_HAN", "dangKyXeId", vid).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(exe, "tep", "INVALID_FILE")).isTrue();
        JsonNode fake = body(request(r1205, "/api/resident/vehicle-requests", new MockMultipartFile("tep", "mau.pdf", "application/pdf", PNG),
                "loaiYeuCau", "GIA_HAN", "dangKyXeId", vid).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(fake, "tep", "INVALID_FILE")).isTrue();
        assertThat(body(mvc.perform(auth(get("/api/resident/vehicle-requests"), r1205))).findValuesAsText("loaiYeuCau")).doesNotContain("GIA_HAN"); // không lưu gì

        JsonNode ok = created(request(r1205, "/api/resident/vehicle-requests", new MockMultipartFile("tep", "bieu mau gia han.pdf", "application/pdf", PDF),
                "loaiYeuCau", "GIA_HAN", "dangKyXeId", vid));
        long rid = ok.get("id").asLong();
        assertThat(ok.get("coTep").asBoolean()).isTrue();
        assertThat(ok.get("tenTep").asText()).isEqualTo("bieu mau gia han.pdf");
        // đã có yêu cầu đang chờ cho xe này
        JsonNode dup = body(request(r1205, "/api/resident/vehicle-requests", new MockMultipartFile("tep", "m.pdf", "application/pdf", PDF),
                "loaiYeuCau", "GIA_HAN", "dangKyXeId", vid).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(dup, "dangKyXeId", "PENDING")).isTrue();

        // tải tệp: chủ căn và BQL được, căn khác bị 403
        byte[] got = mvc.perform(auth(get("/api/resident/vehicle-requests/" + rid + "/file"), r1205)).andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf")).andReturn().getResponse().getContentAsByteArray();
        assertThat(got).isEqualTo(PDF);
        mvc.perform(auth(get("/api/admin/vehicle-requests/" + rid + "/file"), admin)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/resident/vehicle-requests/" + rid + "/file"), resident("603"))).andExpect(status().isForbidden());

        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/approve"), admin)).andExpect(status().isOk());
        sync();
        assertThat(xeRepo.findById(vehicle.get("id").asLong()).orElseThrow().getHetHan()).isEqualTo(LocalDate.now().plusYears(1));
    }

    @Test
    void cancellationEndsTheVehicleOnlyAfterApproval() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        Long id = apt("1205");
        JsonNode vehicle = body(mvc.perform(auth(get("/api/resident/vehicles"), r1205))).get(0);
        long before = xeRepo.countByCanHoIdAndDenNgayIsNull(id);
        long rid = created(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "HUY",
                "dangKyXeId", vehicle.get("id").asText(), "ghiChu", "Bán xe")).get("id").asLong();
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isEqualTo(before); // vẫn đang hiệu lực
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/approve"), admin)).andExpect(status().isOk());
        sync();
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isEqualTo(before - 1);
        assertThat(xeRepo.findById(vehicle.get("id").asLong()).orElseThrow().getDenNgay()).isEqualTo(LocalDate.now());
    }

    @Test
    void rejectNeedsAReasonAndResidentsCannotDecide() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        long rid = created(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "DANG_KY_MOI",
                "bienSo", "30K-123.99", "loaiXe", "O_TO")).get("id").asLong();
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/approve"), r1205)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/reject"), r1205).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        JsonNode noReason = body(mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/reject"), admin)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(noReason, "lyDo", "REQUIRED")).isTrue();
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/reject"), admin).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("lyDo", "Biển số không khớp giấy tờ"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.trangThai").value("TU_CHOI"));
        mvc.perform(auth(get("/api/resident/vehicle-requests"), r1205)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lyDoTuChoi").value("Biển số không khớp giấy tờ"));
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/reject"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("lyDo", "Lần hai ok")))).andExpect(status().isConflict());
        assertThat(xeRepo.existsByBienSoAndDenNgayIsNull("30K-123.99")).isFalse();
    }

    @Test
    void residentsOnlyTouchTheirOwnVehiclesAndCanWithdrawPendingRequests() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        String r603 = resident("603");
        JsonNode other = body(mvc.perform(auth(get("/api/resident/vehicles"), r1205))).get(0);
        JsonNode foreign = body(request(r603, "/api/resident/vehicle-requests", null, "loaiYeuCau", "HUY",
                "dangKyXeId", other.get("id").asText()).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(foreign, "dangKyXeId", "INVALID")).isTrue();

        long rid = created(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "DANG_KY_MOI",
                "bienSo", "51F-222.33", "loaiXe", "XE_MAY")).get("id").asLong();
        mvc.perform(auth(post("/api/resident/vehicle-requests/" + rid + "/cancel"), r603)).andExpect(status().isForbidden());
        mvc.perform(auth(post("/api/resident/vehicle-requests/" + rid + "/cancel"), r1205)).andExpect(status().isOk())
                .andExpect(jsonPath("$.trangThai").value("DA_HUY"));
        mvc.perform(auth(post("/api/resident/vehicle-requests/" + rid + "/cancel"), r1205)).andExpect(status().isConflict());
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + rid + "/approve"), admin)).andExpect(status().isConflict());
    }

    @Test
    void newRequestFormReportsEveryProblemField() throws Exception {
        String r1205 = resident("1205");
        JsonNode empty = body(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "DANG_KY_MOI")
                .andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(empty, "bienSo", "REQUIRED")).isTrue();
        assertThat(hasError(empty, "loaiXe", "REQUIRED")).isTrue();
        JsonNode bad = body(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "DANG_KY_MOI",
                "bienSo", "!!", "loaiXe", "XE_MAY").andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(bad, "bienSo", "INVALID")).isTrue();
        String active = xeRepo.search(apt("1205"), true).get(0).getBienSo();
        JsonNode dup = body(request(r1205, "/api/resident/vehicle-requests", null, "loaiYeuCau", "DANG_KY_MOI",
                "bienSo", active, "loaiXe", "XE_MAY").andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(dup, "bienSo", "DUPLICATE")).isTrue();
        JsonNode noType = body(request(r1205, "/api/resident/vehicle-requests", null).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(noType, "loaiYeuCau", "REQUIRED")).isTrue();
        mvc.perform(auth(get("/api/admin/vehicle-requests"), r1205)).andExpect(status().isForbidden());
    }

    @Test
    void bqlCanStillAddAndDeleteVehiclesDirectly() throws Exception {
        String admin = admin();
        Long id = apt("1205");
        long before = xeRepo.countByCanHoIdAndDenNgayIsNull(id);
        JsonNode created = created(mvc.perform(auth(post("/api/admin/vehicles"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("canHoId", id, "bienSo", "29X-555.55", "loaiXe", "XE_MAY")))));
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isEqualTo(before + 1);
        mvc.perform(auth(post("/api/admin/vehicles/" + created.get("id").asLong() + "/end"), admin)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk());
        sync();
        assertThat(xeRepo.countByCanHoIdAndDenNgayIsNull(id)).isEqualTo(before);
    }
}