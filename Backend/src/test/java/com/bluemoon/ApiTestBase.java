package com.bluemoon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Nền chung cho các test API dùng MockMvc + rollback / shared MockMvc + rollback base for API tests. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
abstract class ApiTestBase {
    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper om;
    @PersistenceContext
    protected EntityManager em;

    protected String json(Object o) throws Exception {
        return om.writeValueAsString(o);
    }

    protected String token(String user, String pass) throws Exception {
        return om.readTree(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", user, "password", pass))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).get("token").asText();
    }

    protected String admin() throws Exception {
        return token("admin", "Admin@123");
    }

    protected String resident(String soCan) throws Exception {
        return token(soCan, "Cudan@123");
    }

    protected static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder b, String token) {
        return b.header("Authorization", "Bearer " + token);
    }

    protected JsonNode body(ResultActions r) throws Exception {
        return om.readTree(r.andReturn().getResponse().getContentAsString());
    }

    /** Ghi xuống CSDL và xóa bộ nhớ đệm để các truy vấn sau thấy dữ liệu cập nhật hàng loạt / flush + clear after bulk updates. */
    protected void sync() {
        em.flush();
        em.clear();
    }
}