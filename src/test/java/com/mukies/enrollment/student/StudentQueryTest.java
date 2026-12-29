package com.mukies.enrollment.student;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.support.TestFixtures;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
class StudentQueryTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    TestFixtures fixtures;

    @Autowired
    EntityManagerFactory emf;

    @Test
    void 목록의_항목에_명세의_모든_필드가_들어_있다() throws Exception {
        Department department = fixtures.department("컴퓨터공학과");
        Student student = fixtures.student(department);
        String item = "$.content[?(@.id == " + student.getId() + ")]";

        mvc.perform(get("/students?size=1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath(item + ".studentNumber").value(student.getStudentNumber()))
                .andExpect(jsonPath(item + ".name").value("김민준"))
                .andExpect(jsonPath(item + ".grade").value(1))
                .andExpect(jsonPath(item + ".departmentId").value(department.getId().intValue()))
                .andExpect(jsonPath(item + ".departmentName").value("컴퓨터공학과"))
                .andExpect(jsonPath("$.content[0].length()").value(6));
    }

    @Test
    void 페이지를_벗어난_값은_400이다() throws Exception {
        for (String query : new String[] {"size=0", "size=1001", "page=-1", "page=a", "size=a"}) {
            mvc.perform(get("/students?" + query))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
    }

    @Test
    void 항목이_늘어도_쿼리는_늘지_않는다() throws Exception {
        for (int i = 0; i < 10; i++) {
            fixtures.student(fixtures.department("학과" + i));
        }

        // 목록, 전체 건수, 학과
        assertThat(countQueries("/students?size=1000")).isBetween(1L, 3L);
    }

    private long countQueries(String url) throws Exception {
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        mvc.perform(get(url)).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }
}
