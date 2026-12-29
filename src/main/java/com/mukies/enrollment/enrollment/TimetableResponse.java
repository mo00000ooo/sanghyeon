package com.mukies.enrollment.enrollment;

import com.mukies.enrollment.course.Course;
import com.mukies.enrollment.course.CourseTime;
import com.mukies.enrollment.student.Student;
import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public record TimetableResponse(
        Long studentId, String studentName, String semester, int totalCredits, List<Entry> entries) {

    /** 한 학기만 운영하므로 학기를 데이터로 관리하지 않는다(Q-16). */
    private static final String SEMESTER = "2027학년도 1학기";

    public record Entry(
            String day, String start, String end, Long courseId, String courseName, int credits, String professorName) {

        private static Entry of(Course course, CourseTime time) {
            return new Entry(
                    time.day().getDisplayName(TextStyle.SHORT, Locale.KOREAN),
                    time.start().toString(),
                    time.end().toString(),
                    course.getId(),
                    course.getName(),
                    course.getCredits(),
                    course.getProfessor().getName());
        }
    }

    static TimetableResponse of(Student student, List<Course> courses) {
        record Slot(Course course, CourseTime time) {
        }
        List<Entry> entries = courses.stream()
                .flatMap(course -> course.getTimes().stream().map(time -> new Slot(course, time)))
                .sorted(Comparator.comparing((Slot slot) -> slot.time().day())
                        .thenComparing(slot -> slot.time().start()))
                .map(slot -> Entry.of(slot.course(), slot.time()))
                .toList();
        int totalCredits = courses.stream().mapToInt(Course::getCredits).sum();
        return new TimetableResponse(student.getId(), student.getName(), SEMESTER, totalCredits, entries);
    }
}
