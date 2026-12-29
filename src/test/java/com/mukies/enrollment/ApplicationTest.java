package com.mukies.enrollment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApplicationTest {

    @Autowired
    MockMvc mvc;

    @Test
    void 헬스체크는_200을_돌려준다() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
    }

    @Test
    void 없는_주소도_공통_오류_형식으로_응답한다() throws Exception {
        mvc.perform(get("/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void Accept가_JSON이_아니어도_JSON으로_응답한다() throws Exception {
        mvc.perform(get("/health").accept("application/xml")).andExpect(status().isOk());
        mvc.perform(get("/courses/0").accept("text/html"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
    }
}
