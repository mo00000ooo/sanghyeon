package com.mukies.enrollment.course;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.time.DayOfWeek;
import java.time.LocalTime;

/** 강의 시간 한 칸. day, start, end는 SQL 예약어라 열 이름을 따로 정한다. */
@Embeddable
public record CourseTime(
        @Column(name = "day_of_week") DayOfWeek day,
        @Column(name = "start_time") LocalTime start,
        @Column(name = "end_time") LocalTime end) {

    /** 끝나는 시각과 시작하는 시각이 같으면 겹치지 않는다(Q-03). */
    public boolean overlaps(CourseTime other) {
        return day == other.day && start.isBefore(other.end) && other.start.isBefore(end);
    }
}
