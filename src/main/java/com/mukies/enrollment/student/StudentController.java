package com.mukies.enrollment.student;

import com.mukies.enrollment.common.PageQuery;
import com.mukies.enrollment.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class StudentController {

    private final StudentService service;

    StudentController(StudentService service) {
        this.service = service;
    }

    @GetMapping("/students")
    public PageResponse<StudentResponse> findAll(@Valid PageQuery query) {
        return service.findAll(query);
    }
}
