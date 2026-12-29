package com.mukies.enrollment.course;

import java.time.format.TextStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public record CourseResponse(
        Long id,
        String name,
        int credits,
        int capacity,
        int enrolled,
        String schedule,
        Long departmentId,
        String departmentName,
        Long professorId,
        String professorName) {

    static CourseResponse of(Course course) {
        return new CourseResponse(
                course.getId(),
                course.getName(),
                course.getCredits(),
                course.getCapacity(),
                course.getEnrolled(),
                schedule(course.getTimes()),
                course.getDepartment().getId(),
                course.getDepartment().getName(),
                course.getProfessor().getId(),
                course.getProfessor().getName());
    }

    private static String schedule(List<CourseTime> times) {
        return times.stream()
                .sorted(Comparator.comparing(CourseTime::day).thenComparing(CourseTime::start))
                .map(time -> "%s %s-%s".formatted(
                        time.day().getDisplayName(TextStyle.SHORT, Locale.KOREAN), time.start(), time.end()))
                .collect(Collectors.joining(", "));
    }
}
