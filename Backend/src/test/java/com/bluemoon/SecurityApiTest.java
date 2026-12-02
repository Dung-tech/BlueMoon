package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Kiểm thử tích hợp bảo mật + API với dữ liệu mẫu (H2) / Security & API integration tests on seeded H2.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SecurityApiTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper om;

    String login(String user, String pass) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + user + "\",\"password\":\"" + pass + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return om.readTree(body).get("token").asText();
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void loginWithWrongPasswordReturns401() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"sai-mat-khau\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void loginWithBlankFieldsReturns400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adminEndpointWithoutTokenReturns401Json() throws Exception {
        mvc.perform(get("/api/admin/apartments"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void invalidTokenReturns401() throws Exception {
        mvc.perform(get("/api/admin/apartments").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminCanReadSeededData() throws Exception {
        String t = login("admin", "Admin@123");
        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
        mvc.perform(get("/api/admin/apartments").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(214)));
        mvc.perform(get("/api/admin/apartments").param("tang", "30").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$[*].loaiCan", everyItem(is("PENTHOUSE"))));
        mvc.perform(get("/api/admin/stats/overview").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tongCanHo").value(214))
                .andExpect(jsonPath("$.tongHoaDon", greaterThan(0)))
                .andExpect(jsonPath("$.theoDotThu", not(empty())));
        mvc.perform(get("/api/admin/fees").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.ma=='GUI_XE_MAY')].donGia").value(contains(70000.0)))
                .andExpect(jsonPath("$[?(@.ma=='GUI_O_TO')].donGia").value(contains(1200000.0)));
    }

    @Test
    void residentIsForbiddenFromAdminButSeesOwnData() throws Exception {
        String t = login("1205", "Cudan@123");
        mvc.perform(get("/api/admin/apartments").header("Authorization", "Bearer " + t))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        mvc.perform(get("/api/resident/invoices").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())))
                .andExpect(jsonPath("$[*].soCan", everyItem(is("1205"))))
                .andExpect(jsonPath("$[0].chiTiet", not(empty())))
                .andExpect(jsonPath("$[*].chiTiet[*].loai", everyItem(notNullValue())));
        mvc.perform(get("/api/resident/apartment").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$.canHo.soCan").value("1205"));
        mvc.perform(get("/api/resident/vehicles").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(3)));
        mvc.perform(get("/api/resident/notifications").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk()).andExpect(jsonPath("$", not(empty())));
    }

    @Test
    void residentCannotReadOtherApartmentInvoice() throws Exception {
        String admin = login("admin", "Admin@123");
        String body = mvc.perform(get("/api/admin/invoices").header("Authorization", "Bearer " + admin))
                .andReturn().getResponse().getContentAsString();
        Long otherId = null;
        for (JsonNode n : om.readTree(body)) {
            if (!"1205".equals(n.get("soCan").asText())) {
                otherId = n.get("id").asLong();
                break;
            }
        }
        assertThat(otherId).isNotNull();
        String t = login("1205", "Cudan@123");
        mvc.perform(get("/api/resident/invoices/" + otherId).header("Authorization", "Bearer " + t))
                .andExpect(status().isForbidden());
    }

    @Test
    void residentCanSubmitFeedback() throws Exception {
        String t = login("603", "Cudan@123");
        mvc.perform(post("/api/resident/feedback").header("Authorization", "Bearer " + t)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tieuDe\":\"Vòi nước rò rỉ\",\"noiDung\":\"Vòi nước khu vực hành lang bị rò rỉ\",\"danhMuc\":\"KY_THUAT\",\"viTri\":\"HANH_LANG\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trangThai").value("MOI"));
    }

    @Test
    void excelExportReturnsXlsx() throws Exception {
        String t = login("admin", "Admin@123");
        byte[] data = mvc.perform(get("/api/admin/export/invoices").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type",
                        startsWith("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(data.length).isGreaterThan(1000);
        assertThat(new String(data, 0, 2)).isEqualTo("PK"); // xlsx = zip
        mvc.perform(get("/api/admin/export/payments").header("Authorization", "Bearer " + t))
                .andExpect(status().isOk());
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
