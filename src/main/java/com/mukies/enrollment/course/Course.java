package com.mukies.enrollment.course;

import com.mukies.enrollment.common.ApiException;
import com.mukies.enrollment.common.ErrorCode;
import com.mukies.enrollment.department.Department;
import com.mukies.enrollment.professor.Professor;
import jakarta.persistence.CheckConstraint;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.List;

@Entity
@Table(check = @CheckConstraint(name = "ck_course_enrolled", constraint = "enrolled >= 0 and enrolled <= capacity"))
public class Course {

    @Id
    private Long id;

    private String name;

    private int credits;

    private int capacity;

    private int enrolled;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Professor professor;

    @ElementCollection
    private List<CourseTime> times;

    protected Course() {
    }

    public Course(Long id, String name, int credits, int capacity, int enrolled, Department department, Professor professor, List<CourseTime> times) {
        this.id = id;
        this.name = name;
        this.credits = credits;
        this.capacity = capacity;
        this.enrolled = enrolled;
        this.department = department;
        this.professor = professor;
        this.times = times;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public int getCredits() {
        return credits;
    }

    public int getCapacity() {
        return capacity;
    }

    public int getEnrolled() {
        return enrolled;
    }

    public Department getDepartment() {
        return department;
    }

    public Professor getProfessor() {
        return professor;
    }

    public List<CourseTime> getTimes() {
        return times;
    }

    public boolean overlaps(Course other) {
        return times.stream().anyMatch(time -> other.times.stream().anyMatch(time::overlaps));
    }

    /** 자리를 하나 차지한다. 강좌 행을 잠그고 다시 읽은 뒤에만 호출한다(Q-07). */
    public void occupySeat() {
        if (enrolled >= capacity) {
            throw new ApiException(ErrorCode.COURSE_FULL);
        }
        enrolled++;
    }

    /** 자리를 하나 비운다. 강좌 행을 잠그고 다시 읽은 뒤에만 호출한다(Q-07). */
    public void releaseSeat() {
        enrolled--;
    }
}
