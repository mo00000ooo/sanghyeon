package com.mukies.enrollment.student;

public record StudentResponse(
        Long id, String studentNumber, String name, int grade, Long departmentId, String departmentName) {

    static StudentResponse of(Student student) {
        return new StudentResponse(
                student.getId(),
                student.getStudentNumber(),
                student.getName(),
                student.getGrade(),
                student.getDepartment().getId(),
                student.getDepartment().getName());
    }
}
