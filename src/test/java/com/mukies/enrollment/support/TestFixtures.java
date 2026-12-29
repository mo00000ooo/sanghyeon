package com.mukies.enrollment.support;

import com.mukies.enrollment.course.Course;
import com.mukies.enrollment.course.CourseTime;
import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.professor.Professor;
import com.mukies.enrollment.student.Student;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.transaction.annotation.Transactional;

/** 테스트에 필요한 자료를 만들어 커밋한다. {@code @Import(TestFixtures.class)}로 쓴다. */
@TestComponent
@Transactional
public class TestFixtures {

    private static final AtomicLong IDS = new AtomicLong(1_000_000);

    private final EntityManager em;

    TestFixtures(EntityManager em) {
        this.em = em;
    }

    public Department department(String name) {
        return save(new Department(IDS.incrementAndGet(), name));
    }

    public Student student(Department department) {
        long id = IDS.incrementAndGet();
        return save(new Student(id, "2027" + id, "김민준", 1, department));
    }

    public Professor professor(Department department) {
        return save(new Professor(IDS.incrementAndGet(), "이서연", department));
    }

    public Course course(Department department, int credits, int capacity, CourseTime... times) {
        return save(new Course(IDS.incrementAndGet(), "자료구조", credits, capacity, 0,
                department, professor(department), List.of(times)));
    }

    /** 예: {@code time(MONDAY, "09:00", "10:30")} */
    public static CourseTime time(DayOfWeek day, String start, String end) {
        return new CourseTime(day, LocalTime.parse(start), LocalTime.parse(end));
    }

    private <T> T save(T entity) {
        em.persist(entity);
        return entity;
    }
}
