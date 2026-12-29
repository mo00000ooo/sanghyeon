package com.mukies.enrollment.enrollment;

import static com.mukies.enrollment.support.TestFixtures.time;
import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static java.time.DayOfWeek.TUESDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.mukies.enrollment.course.Course;
import com.mukies.enrollment.course.CourseRepository;
import com.mukies.enrollment.course.CourseTime;
import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.student.Student;
import com.mukies.enrollment.support.TestFixtures;
import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestFixtures.class)
class EnrollmentRuleTest {

    private static final long UNKNOWN_ID = 999_999_999;
    private static final CourseTime MON_9 = time(MONDAY, "09:00", "10:30");
    private static final CourseTime MON_10_30 = time(MONDAY, "10:30", "12:00");
    private static final CourseTime TUE_9 = time(TUESDAY, "09:00", "10:30");
    private static final CourseTime WED_9 = time(WEDNESDAY, "09:00", "10:30");
    private static final CourseTime FRI_9 = time(FRIDAY, "09:00", "10:30");

    @Autowired
    MockMvc mvc;
    @Autowired
    TestFixtures fixtures;
    @Autowired
    CourseRepository courses;
    @Autowired
    EnrollmentRepository enrollments;
    @Autowired
    EntityManagerFactory emf;

    Department department;
    Student student;

    @BeforeEach
    void setUp() {
        department = fixtures.department("컴퓨터공학과");
        student = fixtures.student(department);
    }

    @Test
    void 신청하면_인원이_늘고_학점_합을_돌려준다() throws Exception {
        enrolled(course(3, 30, MON_9));
        Course course = course(2, 30, TUE_9);

        enroll(student, course)
                .andExpect(status().isCreated())
                .andExpect(header().string("Location",
                        "/students/" + student.getId() + "/enrollments/" + course.getId()))
                .andExpect(content().json("""
                        {"studentId": %d, "courseId": %d, "courseName": "자료구조", "credits": 2, "totalCredits": 5}
                        """.formatted(student.getId(), course.getId())));

        assertSeats(course, 1);
    }

    @Test
    void 취소하면_인원이_줄고_다시_신청할_수_있다() throws Exception {
        Course course = course(3, 1, MON_9);
        enrolled(course);

        cancel(student, course).andExpect(status().isNoContent()).andExpect(content().string(""));
        assertSeats(course, 0);

        enroll(student, course).andExpect(status().isCreated());
        assertSeats(course, 1);
    }

    @Test
    void 두_번_취소해도_인원은_한_번만_줄어든다() throws Exception {
        Course course = course(3, 30, MON_9);
        enrolled(course);
        enroll(fixtures.student(department), course).andExpect(status().isCreated());

        cancel(student, course).andExpect(status().isNoContent());
        rejected(cancel(student, course), 404, "ENROLLMENT_NOT_FOUND");

        assertSeats(course, 1);
    }

    @Test
    void 다른_학생이_신청한_강좌는_취소되지_않는다() throws Exception {
        Course course = course(3, 30, MON_9);
        enrolled(course);

        rejected(cancel(fixtures.student(department), course), 404, "ENROLLMENT_NOT_FOUND");

        assertSeats(course, 1);
    }

    @Test
    void 정확히_18학점이면_신청된다() throws Exception {
        enrolled(course(15, 30, MON_9));

        enroll(student, course(3, 30, TUE_9))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalCredits").value(18));
    }

    @Test
    void 합이_19학점이면_거절된다() throws Exception {
        enrolled(course(16, 30, MON_9));
        Course course = course(3, 30, TUE_9);

        rejected(enroll(student, course), 409, "CREDIT_LIMIT_EXCEEDED");

        assertSeats(course, 0);
        assertThat(enrollments.findByStudentId(student.getId())).hasSize(1);
    }

    @Test
    void 시간이_일부만_겹쳐도_거절된다() throws Exception {
        enrolled(course(3, 30, MON_9));
        Course course = course(3, 30, time(MONDAY, "10:00", "11:30"));

        rejected(enroll(student, course), 409, "SCHEDULE_CONFLICT");

        assertSeats(course, 0);
    }

    @Test
    void 주_2회_중_하루만_겹쳐도_거절된다() throws Exception {
        enrolled(course(3, 30, MON_9, WED_9));
        Course course = course(3, 30, WED_9, FRI_9);

        rejected(enroll(student, course), 409, "SCHEDULE_CONFLICT");

        assertSeats(course, 0);
    }

    @Test
    void 끝나는_시각과_시작하는_시각이_같으면_신청된다() throws Exception {
        enrolled(course(3, 30, MON_10_30));

        enroll(student, course(3, 30, MON_9)).andExpect(status().isCreated());
        enroll(student, course(3, 30, time(MONDAY, "12:00", "13:30"))).andExpect(status().isCreated());
    }

    @Test
    void 이미_신청한_강좌는_거절된다() throws Exception {
        Course course = course(3, 30, MON_9);
        enrolled(course);

        rejected(enroll(student, course), 409, "ALREADY_ENROLLED");

        assertSeats(course, 1);
    }

    @Test
    void 정원이_차면_거절된다() throws Exception {
        Course course = fullCourse(3, MON_9);

        rejected(enroll(student, course), 409, "COURSE_FULL");

        assertSeats(course, 1);
        assertThat(enrollments.findByStudentId(student.getId())).isEmpty();
    }

    @Test
    void 중복은_학점과_시간과_정원보다_먼저_검사한다() throws Exception {
        Course course = course(10, 1, MON_9);
        enrolled(course);

        rejected(enroll(student, course), 409, "ALREADY_ENROLLED");
    }

    @Test
    void 학점은_시간과_정원보다_먼저_검사한다() throws Exception {
        enrolled(course(16, 30, MON_9));

        rejected(enroll(student, fullCourse(3, MON_9)), 409, "CREDIT_LIMIT_EXCEEDED");
    }

    @Test
    void 시간은_정원보다_먼저_검사한다() throws Exception {
        enrolled(course(3, 30, MON_9));

        rejected(enroll(student, fullCourse(3, MON_9)), 409, "SCHEDULE_CONFLICT");
    }

    @Test
    void 없는_학생과_강좌는_404이고_학생을_먼저_검사한다() throws Exception {
        long studentId = student.getId();
        long courseId = course(3, 30, MON_9).getId();

        rejected(enroll(UNKNOWN_ID, courseId), 404, "STUDENT_NOT_FOUND");
        rejected(enroll(UNKNOWN_ID, UNKNOWN_ID), 404, "STUDENT_NOT_FOUND");
        rejected(enroll(studentId, UNKNOWN_ID), 404, "COURSE_NOT_FOUND");
        rejected(cancel(UNKNOWN_ID, courseId), 404, "STUDENT_NOT_FOUND");
        rejected(cancel(UNKNOWN_ID, UNKNOWN_ID), 404, "STUDENT_NOT_FOUND");
        rejected(cancel(studentId, UNKNOWN_ID), 404, "COURSE_NOT_FOUND");
        rejected(cancel(studentId, courseId), 404, "ENROLLMENT_NOT_FOUND");
        rejected(mvc.perform(get("/students/{id}/timetable", UNKNOWN_ID)), 404, "STUDENT_NOT_FOUND");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "{", "{}", "{\"courseId\": null}", "{\"courseId\": \"abc\"}",
        "{\"courseId\": 1.5}", "{\"courseId\": \"1\"}", "[]"})
    void 본문이_잘못되면_학생을_찾기_전에_400이다(String body) throws Exception {
        rejected(enroll(UNKNOWN_ID, body), 400, "INVALID_REQUEST");
    }

    @Test
    void 숫자가_아닌_ID는_400이다() throws Exception {
        rejected(mvc.perform(post("/students/abc/enrollments")
                .contentType(MediaType.APPLICATION_JSON).content("{\"courseId\": 1}")), 400, "INVALID_REQUEST");
        rejected(mvc.perform(delete("/students/abc/enrollments/1")), 400, "INVALID_REQUEST");
        rejected(mvc.perform(delete("/students/1/enrollments/abc")), 400, "INVALID_REQUEST");
        rejected(mvc.perform(get("/students/abc/timetable")), 400, "INVALID_REQUEST");
    }

    @Test
    void 시간표는_요일과_시작_시각_순서로_정렬된다() throws Exception {
        Course late = course(3, 30, WED_9, MON_10_30);
        Course early = course(2, 30, MON_9);
        enrolled(late);
        enrolled(early);

        timetable()
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "studentId": %1$d, "studentName": "김민준", "semester": "2027학년도 1학기", "totalCredits": 5,
                          "entries": [
                            {"day": "월", "start": "09:00", "end": "10:30", "courseId": %3$d, "courseName": "자료구조", "credits": 2, "professorName": "이서연"},
                            {"day": "월", "start": "10:30", "end": "12:00", "courseId": %2$d, "courseName": "자료구조", "credits": 3, "professorName": "이서연"},
                            {"day": "수", "start": "09:00", "end": "10:30", "courseId": %2$d, "courseName": "자료구조", "credits": 3, "professorName": "이서연"}
                          ]
                        }
                        """.formatted(student.getId(), late.getId(), early.getId()),
                        JsonCompareMode.STRICT));
    }

    @Test
    void 신청한_강좌가_없으면_시간표가_비어_있다() throws Exception {
        timetable()
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCredits").value(0))
                .andExpect(jsonPath("$.entries").isArray())
                .andExpect(jsonPath("$.entries").isEmpty());
    }

    @Test
    void 강좌가_늘어도_시간표의_쿼리_수는_같다() throws Exception {
        enrolled(course(3, 30, MON_9));
        long withOneCourse = timetableQueryCount();

        for (CourseTime time : List.of(TUE_9, WED_9, time(THURSDAY, "09:00", "10:30"), FRI_9)) {
            enrolled(course(3, 30, time));
        }

        assertThat(withOneCourse).isPositive();
        assertThat(timetableQueryCount()).isEqualTo(withOneCourse);
    }

    private long timetableQueryCount() throws Exception {
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        try {
            statistics.clear();
            timetable().andExpect(status().isOk());
            return statistics.getPrepareStatementCount();
        } finally {
            statistics.setStatisticsEnabled(false);
        }
    }

    private Course course(int credits, int capacity, CourseTime... times) {
        return fixtures.course(department, credits, capacity, times);
    }

    private Course fullCourse(int credits, CourseTime... times) throws Exception {
        Course course = course(credits, 1, times);
        enroll(fixtures.student(department), course).andExpect(status().isCreated());
        return course;
    }

    private void enrolled(Course course) throws Exception {
        enroll(student, course).andExpect(status().isCreated());
    }

    private ResultActions enroll(Student student, Course course) throws Exception {
        return enroll(student.getId(), course.getId());
    }

    private ResultActions enroll(long studentId, long courseId) throws Exception {
        return enroll(studentId, "{\"courseId\": %d}".formatted(courseId));
    }

    private ResultActions enroll(long studentId, String body) throws Exception {
        return mvc.perform(post("/students/{id}/enrollments", studentId)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private ResultActions cancel(Student student, Course course) throws Exception {
        return cancel(student.getId(), course.getId());
    }

    private ResultActions cancel(long studentId, long courseId) throws Exception {
        return mvc.perform(delete("/students/{id}/enrollments/{courseId}", studentId, courseId));
    }

    private ResultActions timetable() throws Exception {
        return mvc.perform(get("/students/{id}/timetable", student.getId()));
    }

    private void rejected(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    /** 현재 인원이 기대한 값이고 실제 신청 건수와도 같은지 확인한다(I-02). */
    private void assertSeats(Course course, int expected) {
        assertThat(courses.findById(course.getId()).orElseThrow().getEnrolled()).isEqualTo(expected);
        assertThat(enrollments.countByCourseId(course.getId())).isEqualTo(expected);
    }
}
