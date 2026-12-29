package com.mukies.enrollment.professor;

public record ProfessorResponse(
        Long id, String name, Long departmentId, String departmentName) {

    static ProfessorResponse of(Professor professor) {
        return new ProfessorResponse(
                professor.getId(),
                professor.getName(),
                professor.getDepartment().getId(),
                professor.getDepartment().getName());
    }
}
