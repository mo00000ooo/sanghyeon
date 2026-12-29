package com.mukies.enrollment.student;

import com.mukies.enrollment.common.PageQuery;
import com.mukies.enrollment.common.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class StudentService {

    private final StudentRepository students;

    StudentService(StudentRepository students) {
        this.students = students;
    }

    public PageResponse<StudentResponse> findAll(PageQuery query) {
        return PageResponse.of(students.findAll(query.toPageable()), StudentResponse::of);
    }
}
