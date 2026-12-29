package com.mukies.enrollment.department;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mukies.enrollment.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFixtures.class)
class DepartmentQueryTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    TestFixtures fixtures;

    @Test
    void 모든_학과를_ID_순서의_배열로_돌려준다() throws Exception {
        long first = fixtures.department("컴퓨터공학과").getId();
        long second = fixtures.department("경영학과").getId();

        mvc.perform(get("/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[-2:].id", contains((int) first, (int) second)))
                .andExpect(jsonPath("$[-2:].name", contains("컴퓨터공학과", "경영학과")))
                .andExpect(jsonPath("$[-1].length()").value(2));
    }
}
