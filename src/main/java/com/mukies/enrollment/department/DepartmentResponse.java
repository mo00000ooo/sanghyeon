package com.mukies.enrollment.department;

public record DepartmentResponse(Long id, String name) {

    static DepartmentResponse of(Department department) {
        return new DepartmentResponse(department.getId(), department.getName());
    }
}
