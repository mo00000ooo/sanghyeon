package com.mukies.enrollment.student;

import com.mukies.enrollment.department.Department;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

@Entity
public class Student {

    @Id
    private Long id;

    private String studentNumber;

    private String name;

    private int grade;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Department department;

    protected Student() {
    }

    public Student(Long id, String studentNumber, String name, int grade, Department department) {
        this.id = id;
        this.studentNumber = studentNumber;
        this.name = name;
        this.grade = grade;
        this.department = department;
    }

    public Long getId() {
        return id;
    }

    public String getStudentNumber() {
        return studentNumber;
    }

    public String getName() {
        return name;
    }

    public int getGrade() {
        return grade;
    }

    public Department getDepartment() {
        return department;
    }
}
