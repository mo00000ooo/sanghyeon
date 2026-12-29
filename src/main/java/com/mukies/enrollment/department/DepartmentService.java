package com.mukies.enrollment.department;

import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DepartmentService {

    private final DepartmentRepository departments;

    DepartmentService(DepartmentRepository departments) {
        this.departments = departments;
    }

    public List<DepartmentResponse> findAll() {
        return departments.findAll(Sort.by("id")).stream().map(DepartmentResponse::of).toList();
    }
}
