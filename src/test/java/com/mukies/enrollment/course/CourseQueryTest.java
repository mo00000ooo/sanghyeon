package com.mukies.enrollment.course;

import static com.mukies.enrollment.support.TestFixtures.time;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.support.TestFixtures;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class CourseQueryTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    TestFixtures fixtures;

    @Autowired
    EntityManagerFactory emf;

    @Test
    void 강좌_한_건에_명세의_모든_필드가_들어_있다() throws Exception {
        Department department = fixtures.department("컴퓨터공학과");
        Course course = fixtures.course(department, 3, 30, time(MONDAY, "09:00", "10:30"));

        mvc.perform(get("/courses/" + course.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(10))
                .andExpect(jsonPath("$.id").value(course.getId()))
                .andExpect(jsonPath("$.name").value("자료구조"))
                .andExpect(jsonPath("$.credits").value(3))
                .andExpect(jsonPath("$.capacity").value(30))
                .andExpect(jsonPath("$.enrolled").value(0))
                .andExpect(jsonPath("$.schedule").value("월 09:00-10:30"))
                .andExpect(jsonPath("$.departmentId").value(department.getId()))
                .andExpect(jsonPath("$.departmentName").value("컴퓨터공학과"))
                .andExpect(jsonPath("$.professorId").value(course.getProfessor().getId()))
                .andExpect(jsonPath("$.professorName").value("이서연"));
    }

    @Test
    void 강의_시간은_요일과_시작_시각_순서로_정렬한다() throws Exception {
        Course course = fixtures.course(fixtures.department("수학과"), 3, 30,
                time(WEDNESDAY, "13:30", "15:00"),
                time(WEDNESDAY, "09:00", "10:30"),
                time(MONDAY, "15:00", "16:30"));

        mvc.perform(get("/courses/" + course.getId()))
                .andExpect(jsonPath("$.schedule").value("월 15:00-16:30, 수 09:00-10:30, 수 13:30-15:00"));
    }

    @Test
    void 학과로_걸러_ID_순서로_돌려주고_기본_페이지는_0쪽_50건이다() throws Exception {
        Department department = fixtures.department("물리학과");
        Course first = fixtures.course(department, 3, 30);
        fixtures.course(fixtures.department("화학과"), 3, 30);
        Course second = fixtures.course(department, 3, 30);

        mvc.perform(get("/courses?departmentId=" + department.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$.content[*].id",
                        contains(first.getId().intValue(), second.getId().intValue())))
                .andExpect(jsonPath("$.content[0].length()").value(10))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void 학과를_생략하면_모든_학과의_강좌를_조회한다() throws Exception {
        Course first = fixtures.course(fixtures.department("국어국문학과"), 3, 30);
        Course second = fixtures.course(fixtures.department("영어영문학과"), 3, 30);

        mvc.perform(get("/courses?size=1000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(1000))
                .andExpect(jsonPath("$.content[-2:].id",
                        contains(first.getId().intValue(), second.getId().intValue())));
    }

    @Test
    void 페이지_크기만큼_나누고_마지막_페이지를_넘으면_빈_목록이다() throws Exception {
        Department department = fixtures.department("사학과");
        fixtures.course(department, 3, 30);
        Course second = fixtures.course(department, 3, 30);
        String url = "/courses?size=1&departmentId=" + department.getId();

        mvc.perform(get(url + "&page=1"))
                .andExpect(jsonPath("$.content[*].id", contains(second.getId().intValue())))
                .andExpect(jsonPath("$.totalPages").value(2));
        for (String page : new String[] {"2", "1000000"}) {
            mvc.perform(get(url + "&page=" + page))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isEmpty())
                    .andExpect(jsonPath("$.totalElements").value(2));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/courses?size=0", "/courses?size=1001", "/courses?page=-1", "/courses?page=1000001",
        "/courses?page=2147483647&size=1000", "/courses?page=a", "/courses?size=a", "/courses?departmentId=a", "/courses/a"
    })
    void 범위를_벗어나거나_숫자가_아니면_400이다(String url) throws Exception {
        mvc.perform(get(url))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void 없는_학과로_조회하면_404이다() throws Exception {
        mvc.perform(get("/courses?departmentId=0"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DEPARTMENT_NOT_FOUND"));
    }

    @Test
    void 없는_강좌를_조회하면_404이다() throws Exception {
        mvc.perform(get("/courses/0"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COURSE_NOT_FOUND"));
    }

    @Test
    void 강좌가_늘어도_쿼리는_늘지_않는다() throws Exception {
        for (int i = 0; i < 10; i++) {
            fixtures.course(fixtures.department("학과" + i), 3, 30, time(MONDAY, "09:00", "10:30"));
        }

        // 목록, 전체 건수, 학과, 교수, 강의 시간
        assertThat(countQueries("/courses?size=1000")).isBetween(1L, 5L);
    }

    private long countQueries(String url) throws Exception {
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        mvc.perform(get(url)).andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }
}
