package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Biểu mẫu căn hộ: lỗi 400 vẫn giữ `message` cũ nhưng có thêm `errors` theo từng ô bằng tiếng Việt (ngăn sửa căn hộ dùng để hiện lỗi dưới ô).
 * Apartment form: the 400 keeps its old `message` and now also carries Vietnamese per-field `errors`.
 */
class ApartmentValidationErrorsTest extends ApiTestBase {

    private JsonNode errorFor(JsonNode errors, String field) {
        for (JsonNode e : errors) if (field.equals(e.get("field").asText())) return e;
        return null;
    }

    @Test
    void invalidApartmentFormReportsEveryFieldInVietnamese() throws Exception {
        Map<String, Object> bad = new HashMap<>();
        bad.put("soCan", "");
        bad.put("tang", 99);
        bad.put("dienTich", 0);
        bad.put("loaiCan", "CAN_HO");
        bad.put("trangThai", "TRONG");
        JsonNode res = body(mvc.perform(auth(post("/api/admin/apartments"), admin()).contentType(MediaType.APPLICATION_JSON).content(json(bad)))
                .andExpect(status().isBadRequest()));
        assertThat(res.get("message").asText()).startsWith("Dữ liệu không hợp lệ");
        JsonNode errors = res.get("errors");
        assertThat(errors).isNotNull();
        assertThat(errorFor(errors, "soCan").get("message").asText()).isEqualTo("Vui lòng nhập thông tin này");
        assertThat(errorFor(errors, "tang").get("message").asText()).isEqualTo("Giá trị tối đa là 30");
        assertThat(errorFor(errors, "dienTich").get("message").asText()).startsWith("Giá trị tối thiểu là 1");
        assertThat(errorFor(errors, "loaiCan")).isNull();
    }

    @Test
    void tooLongNoteIsReportedAsMaxLength() throws Exception {
        Map<String, Object> bad = new HashMap<>();
        bad.put("soCan", "ZZ1");
        bad.put("tang", 10);
        bad.put("dienTich", 50);
        bad.put("loaiCan", "CAN_HO");
        bad.put("trangThai", "TRONG");
        bad.put("ghiChu", "x".repeat(300));
        JsonNode res = body(mvc.perform(auth(post("/api/admin/apartments"), admin()).contentType(MediaType.APPLICATION_JSON).content(json(bad)))
                .andExpect(status().isBadRequest()));
        assertThat(errorFor(res.get("errors"), "ghiChu").get("message").asText()).isEqualTo("Tối đa 255 ký tự");
    }
}
