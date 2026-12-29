package com.mukies.enrollment.enrollment;

import com.mukies.enrollment.common.ApiException;
import com.mukies.enrollment.common.ErrorCode;
import com.mukies.enrollment.course.Course;
import com.mukies.enrollment.course.CourseRepository;
import com.mukies.enrollment.student.Student;
import com.mukies.enrollment.student.StudentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceException;
import java.util.List;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 신청과 취소는 교착을 피하려고 언제나 학생 행을 먼저, 강좌 행을 나중에 잠근다(Q-08). */
@Service
public class EnrollmentService {

    private static final int MAX_CREDITS = 18;

    private final StudentRepository students;
    private final CourseRepository courses;
    private final EnrollmentRepository enrollments;
    private final EntityManager em;

    EnrollmentService(
            StudentRepository students, CourseRepository courses, EnrollmentRepository enrollments, EntityManager em) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
        this.em = em;
    }

    @Transactional
    public EnrollmentResponse enroll(Long studentId, Long courseId) {
        Student student = lockStudent(studentId);
        Course course = findCourse(courseId);
        int totalCredits = checkStudentRules(enrolledCourses(studentId), course);

        // 인기 강좌의 락을 짧게 잡으려고, 학생에 관한 검사를 모두 마친 뒤에 강좌를 잠근다(Q-05).
        lockCourse(course);
        course.occupySeat();
        enrollments.save(new Enrollment(student, course));
        return new EnrollmentResponse(studentId, courseId, course.getName(), course.getCredits(), totalCredits);
    }

    @Transactional
    public void cancel(Long studentId, Long courseId) {
        lockStudent(studentId);
        Course course = findCourse(courseId);
        Enrollment enrollment = enrollments.findByStudentIdAndCourseId(studentId, courseId)
                .orElseThrow(() -> new ApiException(ErrorCode.ENROLLMENT_NOT_FOUND));

        lockCourse(course);
        course.releaseSeat();
        enrollments.delete(enrollment);
    }

    @Transactional(readOnly = true)
    public TimetableResponse timetable(Long studentId) {
        Student student = students.findById(studentId)
                .orElseThrow(() -> new ApiException(ErrorCode.STUDENT_NOT_FOUND));
        return TimetableResponse.of(student, enrolledCourses(studentId));
    }

    /** 문서에 정한 순서(중복, 학점, 시간)로 검사하고, 신청한 뒤의 학점 합을 돌려준다. */
    private int checkStudentRules(List<Course> enrolled, Course course) {
        if (enrolled.contains(course)) {
            throw new ApiException(ErrorCode.ALREADY_ENROLLED);
        }
        int totalCredits = enrolled.stream().mapToInt(Course::getCredits).sum() + course.getCredits();
        if (totalCredits > MAX_CREDITS) {
            throw new ApiException(ErrorCode.CREDIT_LIMIT_EXCEEDED);
        }
        if (enrolled.stream().anyMatch(course::overlaps)) {
            throw new ApiException(ErrorCode.SCHEDULE_CONFLICT);
        }
        return totalCredits;
    }

    private List<Course> enrolledCourses(Long studentId) {
        return enrollments.findByStudentId(studentId).stream().map(Enrollment::getCourse).toList();
    }

    private Student lockStudent(Long studentId) {
        return students.findByIdForUpdate(studentId)
                .orElseThrow(() -> new ApiException(ErrorCode.STUDENT_NOT_FOUND));
    }

    private Course findCourse(Long courseId) {
        return courses.findById(courseId).orElseThrow(() -> new ApiException(ErrorCode.COURSE_NOT_FOUND));
    }

    /**
     * 강좌 행을 잠그면서 현재 인원을 다시 읽는다. 저장소를 거치지 않은 JPA 예외는 스프링 예외로 바뀌지 않으므로,
     * 락 대기 시간을 넘겼을 때 503으로 응답하도록 여기서 바꾼다.
     */
    private void lockCourse(Course course) {
        try {
            em.refresh(course, LockModeType.PESSIMISTIC_WRITE);
        } catch (PersistenceException e) {
            throw EntityManagerFactoryUtils.convertJpaAccessExceptionIfPossible(e);
        }
    }
}
