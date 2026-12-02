package com.bluemoon;

import com.bluemoon.domain.CuTru;
import com.bluemoon.dto.Requests.CuDanRequest;
import com.bluemoon.dto.Requests.CuTruRequest;
import com.bluemoon.repository.CanHoRepository;
import com.bluemoon.repository.TaiKhoanRepository;
import com.bluemoon.service.PeopleService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Tài khoản theo căn hộ, đổi mật khẩu lần đầu, quỹ đóng góp tự nguyện, nội quy (RBAC), quy ước số căn.
 * One account per apartment, forced first-login password change, voluntary fund, building rules, apartment codes.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountFundRulesApiTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper om;
    @Autowired
    CanHoRepository canHoRepo;
    @Autowired
    TaiKhoanRepository taiKhoanRepo;
    @Autowired
    PeopleService people;

    String json(Object o) throws Exception {
        return om.writeValueAsString(o);
    }

    JsonNode loginBody(String user, String pass) throws Exception {
        return om.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", user, "password", pass))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    String token(String user, String pass) throws Exception {
        return loginBody(user, pass).get("token").asText();
    }

    /** Căn trống 601 + một chủ hộ đang cư trú, chưa có tài khoản / vacant 601 with an active head, no account yet. */
    Long vacantApartmentWithHead() {
        Long canHoId = canHoRepo.findBySoCan("601").orElseThrow().getId();
        Long head = people.createResident(new CuDanRequest("Lê Văn Mới", LocalDate.of(1988, 5, 5), null,
                "077777777777", null, null, null, null)).id();
        people.createResidency(new CuTruRequest(head, canHoId, true, CuTru.QuanHe.CHU_HO, CuTru.LoaiCuTru.THUONG_TRU,
                LocalDate.now(), null, null));
        return canHoId;
    }

    JsonNode grant(String adminToken, Long canHoId) throws Exception {
        return om.readTree(mvc.perform(post("/api/admin/accounts").header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("canHoId", canHoId))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString());
    }

    // ---------- Quy ước số căn ----------

    @Test
    void everySeededApartmentCodeFollowsTheScheme() {
        String scheme = "K0[1-8]|DV[2-5]0[1-3]|([6-9]|1[0-9]|2[0-9])0[1-8]|PH300[12]";
        assertThat(canHoRepo.findAll()).hasSize(214).allSatisfy(c -> assertThat(c.getSoCan()).matches(scheme));
    }

    // ---------- Mỗi căn một tài khoản ----------

    @Test
    void oneAccountPerApartmentWithGeneratedPasswordAndApartmentBecomesOccupied() throws Exception {
        String admin = token("admin", "Admin@123");
        Long canHoId = vacantApartmentWithHead();
        // Giả lập căn đang ghi "Trống" dù đã có chủ hộ: cấp tài khoản phải chuyển sang "Đang ở"
        canHoRepo.findById(canHoId).orElseThrow().setTrangThai(com.bluemoon.domain.CanHo.TrangThai.TRONG);

        JsonNode res = grant(admin, canHoId);
        assertThat(res.get("taiKhoan").get("tenDangNhap").asText()).isEqualTo("601");
        assertThat(res.get("taiKhoan").get("soCan").asText()).isEqualTo("601");
        assertThat(res.get("taiKhoan").get("chuHo").asText()).isEqualTo("Lê Văn Mới");
        assertThat(res.get("taiKhoan").get("cccdChuHo").asText()).isEqualTo("077777777777");
        assertThat(res.get("taiKhoan").get("mustChangePassword").asBoolean()).isTrue();
        assertThat(res.get("matKhauTamThoi").asText()).hasSize(12);
        assertThat(canHoRepo.findById(canHoId).orElseThrow().getTrangThai().name()).isEqualTo("DANG_O");

        // Lần hai cho cùng căn hộ bị từ chối; căn đã có sẵn tài khoản (1205) cũng vậy
        mvc.perform(post("/api/admin/accounts").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("canHoId", canHoId))))
                .andExpect(status().isConflict());
        Long seeded = canHoRepo.findBySoCan("1205").orElseThrow().getId();
        mvc.perform(post("/api/admin/accounts").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("canHoId", seeded))))
                .andExpect(status().isConflict());
        assertThat(taiKhoanRepo.existsByCanHoId(canHoId)).isTrue();
    }

    @Test
    void apartmentWithoutHeadOfHouseholdCannotGetAnAccount() throws Exception {
        String admin = token("admin", "Admin@123");
        Long empty = canHoRepo.findBySoCan("602").orElseThrow().getId();
        mvc.perform(post("/api/admin/accounts").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("canHoId", empty))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("chủ hộ")));
    }

    @Test
    void accountListShowsApartmentHeadAndCccdAndOnlyAdminCanGrant() throws Exception {
        String admin = token("admin", "Admin@123");
        mvc.perform(get("/api/admin/accounts").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tenDangNhap=='1205')].soCan").value(contains("1205")))
                .andExpect(jsonPath("$[?(@.tenDangNhap=='1205')].chuHo").value(contains("Nguyễn Văn An")))
                .andExpect(jsonPath("$[?(@.tenDangNhap=='1205')].cccdChuHo", hasSize(1)));
        String resident = token("1205", "Cudan@123");
        mvc.perform(post("/api/admin/accounts").header("Authorization", "Bearer " + resident)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("canHoId", 1))))
                .andExpect(status().isForbidden());
    }

    // ---------- Bắt đổi mật khẩu lần đầu ----------

    @Test
    void firstLoginForcesPasswordChangeBeforeAnyOtherApi() throws Exception {
        String admin = token("admin", "Admin@123");
        Long canHoId = vacantApartmentWithHead();
        String temp = grant(admin, canHoId).get("matKhauTamThoi").asText();

        JsonNode login = loginBody("601", temp);
        assertThat(login.get("user").get("mustChangePassword").asBoolean()).isTrue();
        String t = login.get("token").asText();

        mvc.perform(get("/api/resident/apartment").header("Authorization", "Bearer " + t))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", containsString("PASSWORD_CHANGE_REQUIRED")));
        mvc.perform(get("/api/resident/invoices").header("Authorization", "Bearer " + t))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.mustChangePassword").value(true));

        mvc.perform(post("/api/auth/change-password").header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("currentPassword", temp, "newPassword", "MatKhauMoi@2026"))))
                .andExpect(status().isOk());

        mvc.perform(get("/api/resident/apartment").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.canHo.soCan").value("601"));
        assertThat(loginBody("601", "MatKhauMoi@2026").get("user").get("mustChangePassword").asBoolean()).isFalse();
    }

    @Test
    void resetPasswordIssuesNewTemporaryPasswordAndForcesChangeAgain() throws Exception {
        String admin = token("admin", "Admin@123");
        Long id = taiKhoanRepo.findByTenDangNhap("603").orElseThrow().getId();
        String temp = om.readTree(mvc.perform(post("/api/admin/accounts/" + id + "/reset-password")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("matKhauTamThoi").asText();
        assertThat(loginBody("603", temp).get("user").get("mustChangePassword").asBoolean()).isTrue();
    }

    // ---------- Quỹ đóng góp tự nguyện ----------

    Long openFundId(String residentToken) throws Exception {
        String body = mvc.perform(get("/api/resident/funds").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].mucToiThieu").value(10000.0))
                .andReturn().getResponse().getContentAsString();
        return om.readTree(body).get(0).get("dotThuId").asLong();
    }

    @Test
    void fundAllowsRepeatedContributionsWithMinimumAndSimulatedTransaction() throws Exception {
        String t = token("1205", "Cudan@123");
        Long fund = openFundId(t);
        String path = "/api/resident/funds/" + fund + "/contribute";
        double before = om.readTree(mvc.perform(get("/api/resident/funds").header("Authorization", "Bearer " + t))
                .andReturn().getResponse().getContentAsString()).get(0).get("daDongGop").asDouble();

        // dưới mức tối thiểu, số lẻ, tiền mặt -> 400, không lưu
        for (String bad : new String[]{"9999", "0", "-5000", "15000.5"}) {
            mvc.perform(post(path).header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"soTien\":" + bad + ",\"phuongThuc\":\"QR\"}"))
                    .andExpect(status().isBadRequest());
        }
        mvc.perform(post(path).header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"soTien\":50000,\"phuongThuc\":\"TIEN_MAT\"}"))
                .andExpect(status().isBadRequest());

        // đúng mức tối thiểu và đóng nhiều lần
        mvc.perform(post(path).header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"soTien\":10000,\"phuongThuc\":\"QR\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.thanhToan.maGiaoDich", startsWith("SIM-")))
                .andExpect(jsonPath("$.thanhToan.phuongThuc").value("QR"));
        mvc.perform(post(path).header("Authorization", "Bearer " + t).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"soTien\":25000,\"phuongThuc\":\"CHUYEN_KHOAN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.quy.daDongGop").value(before + 35000.0));
        mvc.perform(get("/api/resident/funds/" + fund + "/contributions").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].maGiaoDich", everyItem(startsWith("SIM-"))))
                .andExpect(jsonPath("$[?(@.soTien==25000)]", hasSize(1)));
    }

    @Test
    void onlyAdminCreatesFundsAndFundsAreNeverBulkBilled() throws Exception {
        String resident = token("1205", "Cudan@123");
        String admin = token("admin", "Admin@123");
        Long fund = openFundId(resident);
        mvc.perform(post("/api/admin/periods").header("Authorization", "Bearer " + resident)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"maDot\":\"DG-X\",\"ten\":\"Quỹ tự tạo\",\"loai\":\"DONG_GOP\",\"tuNgay\":\"2026-12-01\",\"denNgay\":\"2026-12-31\",\"hanNop\":\"2026-12-31\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/invoices/generate").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("dotThuId", fund))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("không lập hóa đơn hàng loạt")));
        // chỉ các hộ đã đóng góp mới có hóa đơn quỹ
        int invoices = om.readTree(mvc.perform(get("/api/admin/invoices").param("dotThuId", String.valueOf(fund))
                        .header("Authorization", "Bearer " + admin)).andReturn().getResponse().getContentAsString()).size();
        assertThat(invoices).isGreaterThan(0).isLessThan(60);
    }

    // ---------- Nội quy ----------

    @Test
    void rulesAreAdminEditedAndResidentReadOnly() throws Exception {
        String admin = token("admin", "Admin@123");
        String resident = token("1205", "Cudan@123");
        mvc.perform(get("/api/resident/rules").header("Authorization", "Bearer " + resident))
                .andExpect(status().isOk()).andExpect(jsonPath("$", not(empty())));
        mvc.perform(get("/api/resident/rules")).andExpect(status().isUnauthorized());

        String body = json(Map.of("tieuDe", "Giờ yên tĩnh", "noiDung", "Giữ yên lặng từ 22:00 đến 06:00.", "thuTu", 9));
        mvc.perform(post("/api/admin/rules").header("Authorization", "Bearer " + resident)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/rules/1").header("Authorization", "Bearer " + resident)).andExpect(status().isForbidden());

        long id = om.readTree(mvc.perform(post("/api/admin/rules").header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asLong();
        mvc.perform(get("/api/resident/rules").header("Authorization", "Bearer " + resident))
                .andExpect(jsonPath("$[?(@.tieuDe=='Giờ yên tĩnh')]", hasSize(1)));
        // ẩn mục -> cư dân không còn thấy
        mvc.perform(put("/api/admin/rules/" + id).header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("tieuDe", "Giờ yên tĩnh", "noiDung", "x", "thuTu", 9, "hieuLuc", false))))
                .andExpect(status().isOk());
        mvc.perform(get("/api/resident/rules").header("Authorization", "Bearer " + resident))
                .andExpect(jsonPath("$[?(@.tieuDe=='Giờ yên tĩnh')]", hasSize(0)));
        mvc.perform(delete("/api/admin/rules/" + id).header("Authorization", "Bearer " + admin))
                .andExpect(status().isNoContent());
    }
}
