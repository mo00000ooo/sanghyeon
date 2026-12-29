package com.mukies.enrollment;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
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
    void 다른_출처의_화면에서도_호출할_수_있다() throws Exception {
        mvc.perform(options("/students/1/enrollments/1")
                        .header("Origin", "http://localhost:3000")
                        .header("Access-Control-Request-Method", "DELETE"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "*"));
        mvc.perform(get("/courses/0").header("Origin", "http://localhost:3000"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Access-Control-Allow-Origin", "*"))
                .andExpect(header().string("Access-Control-Expose-Headers", "Location, Retry-After"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "/students?size=1001          | size: 1000 이하여야 합니다.",
        "/students?page=-1&size=0     | page: 0 이상이어야 합니다., size: 1 이상이어야 합니다.",
        "/courses?page=a              | page: 정수여야 합니다.",
        "/courses?departmentId=a      | departmentId: 정수여야 합니다.",
        "/students/a/timetable        | studentId: 정수여야 합니다."
    })
    void 잘못된_파라미터는_이름과_이유를_알려_준다(String url, String detail) throws Exception {
        // 메시지가 요청한 쪽의 언어 설정에 따라 바뀌지 않아야 한다.
        mvc.perform(get(url).locale(Locale.ENGLISH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value(detail));
    }

    @Test
    void 잘못된_본문도_이유를_알려_준다() throws Exception {
        String url = "/students/1/enrollments";
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("courseId: 필수입니다."));
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": \"a\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("본문이 올바른 JSON이 아니거나 값의 형식이 다릅니다."));
    }

    @Test
    void 지원하지_않는_메서드와_본문_형식은_따로_구분한다() throws Exception {
        mvc.perform(post("/courses"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", "GET"))
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.detail").doesNotExist());
        mvc.perform(post("/students/1/enrollments").contentType(MediaType.TEXT_PLAIN).content("1"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));
    }

    @Test
    void Accept가_JSON이_아니어도_JSON으로_응답한다() throws Exception {
        mvc.perform(get("/health").accept("application/xml")).andExpect(status().isOk());
        mvc.perform(get("/courses/0").accept("text/html"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
    }
}
