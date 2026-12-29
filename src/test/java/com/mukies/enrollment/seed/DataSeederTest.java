package com.mukies.enrollment.seed;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/** 생성 코드의 계산을 그대로 믿지 않도록, 저장된 데이터를 SQL로 직접 확인한다. */
@SpringBootTest(properties = "app.seed.enabled=true")
@ActiveProfiles("test")
class DataSeederTest {

    @Autowired
    JdbcTemplate jdbc;

    @Test
    void 최소_수량을_넘기고_ID는_1부터_이어진다() {
        assertSequentialIds("department", 10);
        assertSequentialIds("course", 500);
        assertSequentialIds("student", 10_000);
        assertSequentialIds("professor", 100);
    }

    @Test
    void 현재_인원은_정원_이하이고_실제_신청_건수와_같다() {
        assertThat(count("select count(*) from course where enrolled < 0 or enrolled > capacity")).isZero();
        assertThat(count("""
                select count(*) from course c
                where c.enrolled <> (select count(*) from enrollment e where e.course_id = c.id)""")).isZero();
        assertThat(count("select count(*) from course where capacity not between 20 and 60")).isZero();
        assertThat(count("select count(distinct capacity) from course")).isGreaterThan(5);
    }

    @Test
    void 같은_강좌를_두_번_신청한_학생이_없다() {
        assertThat(count("""
                select count(*) from (select 1 from enrollment
                group by student_id, course_id having count(*) > 1)""")).isZero();
    }

    @Test
    void 신청_학점의_합은_18학점_이하이다() {
        assertThat(count("""
                select count(*) from (select 1 from enrollment e join course c on c.id = e.course_id
                group by e.student_id having sum(c.credits) > 18)""")).isZero();
    }

    @Test
    void 한_학생이_신청한_강좌끼리_시간이_겹치지_않는다() {
        assertThat(count("""
                select count(*) from enrollment a
                join enrollment b on b.student_id = a.student_id and b.course_id > a.course_id
                join course_times s on s.course_id = a.course_id
                join course_times t on t.course_id = b.course_id and t.day_of_week = s.day_of_week
                where s.start_time < t.end_time and t.start_time < s.end_time""")).isZero();
    }

    @Test
    void 교수는_자기_학과의_강좌만_맡고_강의_시간이_겹치지_않는다() {
        assertThat(count("""
                select count(*) from course c join professor p on p.id = c.professor_id
                where c.department_id <> p.department_id""")).isZero();
        assertThat(count("""
                select count(*) from course a
                join course b on b.professor_id = a.professor_id and b.id > a.id
                join course_times s on s.course_id = a.id
                join course_times t on t.course_id = b.id and t.day_of_week = s.day_of_week
                where s.start_time < t.end_time and t.start_time < s.end_time""")).isZero();
    }

    @Test
    void 한_학과_안에서_강좌명이_겹치지_않는다() {
        assertThat(count("""
                select count(*) from (select 1 from course
                group by department_id, name having count(*) > 1)""")).isZero();
    }

    @Test
    void 학번은_겹치지_않는다() {
        assertThat(count("select count(distinct student_number) from student")).isEqualTo(count("select count(*) from student"));
    }

    @Test
    void 학생의_30퍼센트에게만_신청이_있고_ID_7000까지는_없다() {
        assertThat(count("select count(*) from enrollment where student_id <= 7000")).isZero();
        assertThat(count("select count(distinct student_id) from enrollment")).isBetween(2_900L, 3_000L);
    }

    @Test
    void 자리가_1명_남은_강좌가_앞쪽_ID에_있다() {
        assertThat(count("select count(*) from course where id <= 10 and capacity - enrolled = 1")).isEqualTo(10);
    }

    @Test
    void 시간이_겹치는_강좌_쌍이_있다() {
        assertThat(count("""
                select count(*) from course_times s
                join course_times t on t.course_id > s.course_id and t.day_of_week = s.day_of_week
                where s.start_time < t.end_time and t.start_time < s.end_time""")).isPositive();
    }

    @Test
    void 학점은_1에서_3까지_섞이고_3학점이_가장_많다() {
        long one = count("select count(*) from course where credits = 1");
        long two = count("select count(*) from course where credits = 2");
        long three = count("select count(*) from course where credits = 3");
        assertThat(one).isPositive();
        assertThat(two).isPositive();
        assertThat(three).isGreaterThan(one + two);
        assertThat(one + two + three).isEqualTo(count("select count(*) from course"));
    }

    /** 요일은 월요일이 0인 순번으로 저장된다. */
    @Test
    void 강의_시간은_평일_여섯_칸이고_3학점만_서로_다른_요일에_두_번이다() {
        assertThat(count("""
                select count(*) from course_times
                where day_of_week not between 0 and 4
                or cast(start_time as varchar) not in
                    ('09:00:00', '10:30:00', '12:00:00', '13:30:00', '15:00:00', '16:30:00')
                or datediff(minute, start_time, end_time) <> 90""")).isZero();
        assertThat(count("""
                select count(*) from (select 1 from course c left join course_times t on t.course_id = c.id
                group by c.id, c.credits
                having count(t.course_id) <> case when c.credits = 3 then 2 else 1 end
                or count(distinct t.day_of_week) <> count(t.course_id))""")).isZero();
    }

    private void assertSequentialIds(String table, long minimum) {
        long rows = count("select count(*) from " + table);
        assertThat(rows).isGreaterThanOrEqualTo(minimum);
        assertThat(count("select min(id) from " + table)).isEqualTo(1);
        assertThat(count("select max(id) from " + table)).isEqualTo(rows);
    }

    private long count(String sql) {
        return jdbc.queryForObject(sql, Long.class);
    }
}
