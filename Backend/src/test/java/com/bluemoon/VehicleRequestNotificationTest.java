package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import com.bluemoon.repository.CanHoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Cư dân nhận thông báo trong ứng dụng khi yêu cầu xe được duyệt / bị từ chối (kèm lý do); căn khác không thấy.
 * Residents get an in-app notice when a vehicle request is approved / rejected (with the reason); other apartments don't.
 */
class VehicleRequestNotificationTest extends ApiTestBase {
    @Autowired CanHoRepository canHoRepo;

    long submit(String token, String plate) throws Exception {
        var b = multipart("/api/resident/vehicle-requests").param("loaiYeuCau", "DANG_KY_MOI").param("bienSo", plate).param("loaiXe", "XE_MAY");
        return body(mvc.perform(auth(b, token)).andExpect(status().isCreated())).get("id").asLong();
    }

    JsonNode notices(String token) throws Exception {
        return body(mvc.perform(auth(get("/api/resident/notifications"), token)).andExpect(status().isOk()));
    }

    boolean anyTitleContains(JsonNode list, String text) {
        for (JsonNode n : list) if (n.get("tieuDe").asText().contains(text)) return true;
        return false;
    }

    @Test
    void approvalAndRejectionNotifyOnlyTheRequestingApartment() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        String r603 = resident("603");
        long ok = submit(r1205, "30F-111.11");
        long bad = submit(r1205, "30F-222.22");

        // chờ duyệt: chưa có thông báo
        assertThat(anyTitleContains(notices(r1205), "30F-111.11")).isFalse();

        mvc.perform(auth(post("/api/admin/vehicle-requests/" + ok + "/approve"), admin)).andExpect(status().isOk());
        mvc.perform(auth(post("/api/admin/vehicle-requests/" + bad + "/reject"), admin).contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("lyDo", "Biển số chưa khớp giấy đăng ký xe")))).andExpect(status().isOk());

        JsonNode mine = notices(r1205);
        assertThat(anyTitleContains(mine, "đã được duyệt: đăng ký mới xe 30F-111.11")).isTrue();
        JsonNode rejected = null;
        for (JsonNode n : mine) if (n.get("tieuDe").asText().contains("30F-222.22")) rejected = n;
        assertThat(rejected).isNotNull();
        assertThat(rejected.get("tieuDe").asText()).contains("bị từ chối");
        assertThat(rejected.get("noiDung").asText()).contains("Biển số chưa khớp giấy đăng ký xe");
        assertThat(rejected.get("soCan").asText()).isEqualTo("1205");

        // căn khác không thấy thông báo riêng của căn 1205
        JsonNode other = notices(r603);
        assertThat(anyTitleContains(other, "30F-111.11")).isFalse();
        assertThat(anyTitleContains(other, "30F-222.22")).isFalse();
    }

    @Test
    void moveOutRejectingPendingRequestsDoesNotCreateNoticesForTheLeavingHousehold() throws Exception {
        String admin = admin();
        String r1205 = resident("1205");
        long id = submit(r1205, "30F-333.33");
        Long apt = canHoRepo.findBySoCan("1205").orElseThrow().getId();
        long before = body(mvc.perform(auth(get("/api/admin/notifications"), admin)).andExpect(status().isOk())).size();
        mvc.perform(auth(post("/api/admin/apartments/" + apt + "/move-out").contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("baoLuuNo", true, "ghiChuNo", "Chủ hộ xác nhận bảo lưu nợ"))), admin)).andExpect(status().isCreated());
        assertThat(id).isPositive();
        assertThat(body(mvc.perform(auth(get("/api/admin/notifications"), admin)).andExpect(status().isOk())).size()).isEqualTo(before); // tài khoản đã xóa, không còn ai để báo
    }
}