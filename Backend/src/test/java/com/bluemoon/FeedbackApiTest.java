package com.bluemoon;

import com.bluemoon.repository.PhanAnhRepository;
import com.bluemoon.repository.TaiKhoanRepository;
import com.bluemoon.service.FeedbackAiScreener;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Phản ánh có cấu trúc qua API: 422 theo từng trường, không lưu khi sai, chống trùng, giới hạn tần suất (429).
 * Structured feedback through the API: per-field 422, nothing saved when invalid, duplicate guard, rate limit (429).
 */
class FeedbackApiTest extends ApiTestBase {
    @Autowired PhanAnhRepository phanAnhRepo;
    @Autowired TaiKhoanRepository taiKhoanRepo;
    @Autowired ApplicationContext ctx;

    Map<String, Object> valid(String title) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("danhMuc", "KY_THUAT");
        m.put("viTri", "THANG_MAY");
        m.put("tieuDe", title);
        m.put("noiDung", "Thang máy số 2 dừng giữa tầng 8 và tầng 9 khoảng hai phút rồi mới chạy tiếp.");
        m.put("ngayXayRa", LocalDateTime.now().toLocalDate().toString());
        return m;
    }

    ResultActions send(String token, Object body) throws Exception {
        return mvc.perform(auth(post("/api/resident/feedback"), token).contentType(MediaType.APPLICATION_JSON).content(json(body)));
    }

    boolean hasError(JsonNode res, String field, String code) {
        for (JsonNode e : res.get("errors")) {
            if (field.equals(e.get("field").asText()) && code.equals(e.get("code").asText())) return true;
        }
        return false;
    }

    @Test
    void emptyFormReturns422WithEveryRequiredFieldAndSavesNothing() throws Exception {
        String t = resident("603");
        long before = phanAnhRepo.count();
        JsonNode res = body(send(t, Map.of()).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422)));
        for (String f : new String[]{"danhMuc", "viTri", "tieuDe", "noiDung"}) {
            assertThat(hasError(res, f, "REQUIRED")).as(f).isTrue();
        }
        assertThat(res.get("errors").get(0).get("message").asText()).isNotBlank();
        assertThat(phanAnhRepo.count()).isEqualTo(before);
    }

    @Test
    void spamLikeContentIsRejectedPerFieldAndNotSaved() throws Exception {
        String t = resident("603");
        long before = phanAnhRepo.count();
        Map<String, Object> m = valid("aaaaaaaaaaaa");
        m.put("noiDung", "Xem ngay http://kiem-tien.xyz/abc và www.cho-vay.vn để nhận quà miễn phí hôm nay nhé các bạn");
        m.put("danhMuc", "SPAM");
        m.put("ngayXayRa", "2999-01-01");
        JsonNode res = body(send(t, m).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(res, "tieuDe", "REPEATED_CHARS")).isTrue();
        assertThat(hasError(res, "noiDung", "LINK_SPAM")).isTrue();
        assertThat(hasError(res, "danhMuc", "INVALID")).isTrue();
        assertThat(hasError(res, "ngayXayRa", "FUTURE")).isTrue();
        assertThat(phanAnhRepo.count()).isEqualTo(before);
    }

    @Test
    void validFeedbackIsSavedWithLocationAndAdminSeesIt() throws Exception {
        String t = resident("603");
        mvc.perform(auth(post("/api/resident/feedback"), t).contentType(MediaType.APPLICATION_JSON).content(json(valid("Thang máy số 2 bị dừng giữa chừng"))))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.viTri").value("THANG_MAY"))
                .andExpect(jsonPath("$.trangThai").value("MOI"));
        mvc.perform(auth(get("/api/admin/feedback"), admin())).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.tieuDe=='Thang máy số 2 bị dừng giữa chừng')].viTri").value(org.hamcrest.Matchers.contains("THANG_MAY")));
    }

    @Test
    void identicalFeedbackWithin24HoursIsADuplicate() throws Exception {
        String t = resident("603");
        send(t, valid("Thang máy số 2 bị dừng giữa chừng")).andExpect(status().isCreated());
        JsonNode res = body(send(t, valid("thang máy số 2  bị dừng giữa chừng")).andExpect(status().isUnprocessableEntity()));
        assertThat(hasError(res, "noiDung", "DUPLICATE")).isTrue();
    }

    @Test
    void rateLimitReturns429AfterTooManyFeedbackInTheWindow() throws Exception {
        String t = resident("603");
        Long id = taiKhoanRepo.findByTenDangNhap("603").orElseThrow().getId();
        long existing = phanAnhRepo.countByNguoiGuiIdAndCreatedAtAfter(id, LocalDateTime.now(ZoneOffset.UTC).minusMinutes(10));
        int allowed = (int) Math.max(0, 5 - existing);
        for (int i = 0; i < allowed; i++) {
            Map<String, Object> m = valid("Phản ánh số " + (i + 1) + " về thang máy");
            m.put("noiDung", "Lần " + (i + 1) + ": thang máy số 2 dừng giữa tầng 8 và tầng 9 khá lâu mới chạy tiếp.");
            send(t, m).andExpect(status().isCreated());
        }
        long saved = phanAnhRepo.count();
        send(t, valid("Phản ánh vượt giới hạn tần suất")).andExpect(status().isTooManyRequests());
        assertThat(phanAnhRepo.count()).isEqualTo(saved);
    }

    @Test
    void anonymousCannotPostAndNoAiScreenerIsRegisteredByDefault() throws Exception {
        mvc.perform(post("/api/resident/feedback").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
        assertThat(ctx.getBeanProvider(FeedbackAiScreener.class).getIfAvailable()).isNull();
    }
}