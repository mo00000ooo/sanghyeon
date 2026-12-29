package com.mukies.enrollment.seed;

import com.mukies.enrollment.course.Course;
import com.mukies.enrollment.course.CourseTime;
import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.enrollment.Enrollment;
import com.mukies.enrollment.enrollment.EnrollmentService;
import com.mukies.enrollment.professor.Professor;
import com.mukies.enrollment.seed.SeedTokens.Major;
import com.mukies.enrollment.student.Student;
import jakarta.persistence.EntityManager;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서버를 시작할 때 초기 데이터를 만든다.
 *
 * <p>ApplicationRunner는 포트가 열린 뒤에 실행되어 데이터가 없는 상태로 요청을 받을 수 있다. 빈이 모두 만들어진
 * 직후이자 웹 서버가 포트를 열기 전인 이 시점에 실행해야 헬스체크가 응답할 때 데이터도 준비되어 있다(D-05).
 */
@Component
@ConditionalOnBooleanProperty("app.seed.enabled")
class DataSeeder implements SmartInitializingSingleton {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private static final long RANDOM_SEED = 20270302;
    private static final int STUDENTS = 10_000;
    /** 이 ID까지의 학생에게는 신청을 넣지 않아, 평가자가 신청 내역이 없는 학생을 바로 고를 수 있다(Q-22). */
    private static final int STUDENTS_WITHOUT_ENROLLMENT = 7_000;
    /** ID가 1번부터 이 번호까지인 강좌는 자리를 정확히 1명 남긴다(Q-23). */
    private static final int ONE_SEAT_LEFT_COURSES = 10;
    private static final int SEMESTER_YEAR = 2027;

    private final EntityManager em;
    private final TransactionTemplate transaction;

    DataSeeder(EntityManager em, TransactionTemplate transaction) {
        this.em = em;
        this.transaction = transaction;
    }

    @Override
    public void afterSingletonsInstantiated() {
        long startedAt = System.nanoTime();
        SeedData data = new Generator().generate();
        transaction.executeWithoutResult(status -> {
            // ID를 직접 정한 엔티티를 saveAll로 저장하면 이미 있는지 건마다 조회하므로 persist를 쓴다.
            data.departments.forEach(em::persist);
            data.professors.forEach(em::persist);
            data.students.forEach(em::persist);
            data.courses.forEach(em::persist);
            data.enrollments.forEach(em::persist);
        });
        log.info("초기 데이터 생성 완료: 학과 {}, 교수 {}, 강좌 {}, 학생 {}, 신청 {}건, {}ms",
                data.departments.size(), data.professors.size(), data.courses.size(), data.students.size(),
                data.enrollments.size(), (System.nanoTime() - startedAt) / 1_000_000);
    }

    private static class SeedData {

        final List<Department> departments = new ArrayList<>();
        final List<Professor> professors = new ArrayList<>();
        final List<Course> courses = new ArrayList<>();
        final List<Student> students = new ArrayList<>();
        final List<Enrollment> enrollments = new ArrayList<>();
    }

    /** 시드를 고정한 난수로 메모리에서 모두 만든다. 저장하기 전에 신청 인원까지 정해져 UPDATE가 나가지 않는다. */
    private static class Generator {

        private final Random random = new Random(RANDOM_SEED);
        private final SeedData data = new SeedData();

        SeedData generate() {
            for (Major major : SeedTokens.MAJORS) {
                addDepartment(major);
            }
            addStudents();
            addEnrollments();
            return data;
        }

        private void addDepartment(Major major) {
            Department department = new Department(data.departments.size() + 1L, major.name());
            data.departments.add(department);

            // 교수 한 명이 한 과목의 세 강좌(기본, 고급, 실습)를 맡는다.
            List<Professor> professors = new ArrayList<>();
            List<List<CourseTime>> freeSlots = new ArrayList<>();
            for (int i = 0; i < major.subjects().size(); i++) {
                professors.add(new Professor(data.professors.size() + i + 1L, personName(), department));
                freeSlots.add(shuffledWeek());
            }
            data.professors.addAll(professors);

            for (int i = 0; i < professors.size(); i++) {
                addCourse(major.subjects().get(i), 3, professors.get(i), freeSlots.get(i));
            }
            for (int i = 0; i < professors.size(); i++) {
                addCourse("고급 " + major.subjects().get(i), 3, professors.get(i), freeSlots.get(i));
            }
            for (int i = 0; i < professors.size(); i++) {
                addCourse(major.subjects().get(i) + " " + major.practice(), 1 + i % 2, professors.get(i), freeSlots.get(i));
            }
        }

        private List<CourseTime> shuffledWeek() {
            List<CourseTime> slots = new ArrayList<>();
            for (int day = 1; day <= 5; day++) {
                for (int period = 0; period < 6; period++) {
                    LocalTime start = LocalTime.of(9, 0).plusMinutes(90L * period);
                    slots.add(new CourseTime(DayOfWeek.of(day), start, start.plusMinutes(90)));
                }
            }
            Collections.shuffle(slots, random);
            return slots;
        }

        /** 교수의 빈 시간에서 꺼내 쓰므로 한 교수의 강의 시간은 겹치지 않는다(I-08). */
        private void addCourse(String name, int credits, Professor professor, List<CourseTime> freeSlots) {
            List<CourseTime> times = new ArrayList<>();
            times.add(freeSlots.removeLast());
            if (credits == 3) {
                CourseTime second = freeSlots.stream()
                        .filter(slot -> slot.day() != times.getFirst().day())
                        .findFirst().orElseThrow();
                freeSlots.remove(second);
                times.add(second);
            }
            int capacity = 20 + 5 * random.nextInt(9);
            data.courses.add(new Course(data.courses.size() + 1L, name, credits, capacity, 0,
                    professor.getDepartment(), professor, times));
        }

        private void addStudents() {
            int[] lastNumber = new int[5];
            for (int i = 0; i < STUDENTS; i++) {
                int grade = 1 + random.nextInt(4);
                String studentNumber = "%d%04d".formatted(SEMESTER_YEAR + 1 - grade, ++lastNumber[grade]);
                data.students.add(new Student(i + 1L, studentNumber, personName(), grade, pick(data.departments)));
            }
        }

        private void addEnrollments() {
            List<Timetable> timetables = data.students.subList(STUDENTS_WITHOUT_ENROLLMENT, STUDENTS).stream()
                    .map(Timetable::new).toList();

            for (Course course : data.courses.subList(0, ONE_SEAT_LEFT_COURSES)) {
                while (course.getEnrolled() < course.getCapacity() - 1) {
                    enroll(pick(timetables), course);
                }
            }

            List<Course> openCourses = data.courses.subList(ONE_SEAT_LEFT_COURSES, data.courses.size());
            for (Timetable timetable : timetables) {
                List<Course> majorCourses = openCourses.stream()
                        .filter(course -> course.getDepartment() == timetable.student.getDepartment()).toList();
                int targetCredits = 6 + random.nextInt(EnrollmentService.MAX_CREDITS - 6 + 1);
                // 남은 강좌가 모두 겹치거나 마감이면 목표를 채울 수 없으므로 시도 횟수를 제한한다.
                for (int attempt = 0; attempt < 50 && timetable.credits < targetCredits; attempt++) {
                    boolean otherMajor = random.nextBoolean();
                    enroll(timetable, pick(otherMajor ? openCourses : majorCourses));
                }
            }
        }

        private void enroll(Timetable timetable, Course course) {
            // 같은 강좌는 자기 자신과 시간이 겹치므로 중복 신청도 여기서 걸러진다.
            if (course.getEnrolled() < course.getCapacity()
                    && timetable.credits + course.getCredits() <= EnrollmentService.MAX_CREDITS
                    && timetable.courses.stream().noneMatch(course::overlaps)) {
                course.occupySeat();
                timetable.courses.add(course);
                timetable.credits += course.getCredits();
                data.enrollments.add(new Enrollment(timetable.student, course));
            }
        }

        private String personName() {
            return pick(SeedTokens.SURNAMES) + pick(SeedTokens.GIVEN_NAMES);
        }

        private <T> T pick(List<T> items) {
            return items.get(random.nextInt(items.size()));
        }
    }

    private static class Timetable {

        final Student student;
        final List<Course> courses = new ArrayList<>();
        int credits;

        Timetable(Student student) {
            this.student = student;
        }
    }
}
