package com.mukies.enrollment.course;

import com.mukies.enrollment.common.PageQuery;
import com.mukies.enrollment.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CourseController {

    private final CourseService service;

    CourseController(CourseService service) {
        this.service = service;
    }

    @GetMapping("/courses")
    public PageResponse<CourseResponse> findAll(
            @RequestParam(required = false) Long departmentId, @Valid PageQuery query) {
        return service.findAll(departmentId, query);
    }

    @GetMapping("/courses/{courseId}")
    public CourseResponse find(@PathVariable Long courseId) {
        return service.find(courseId);
    }
}
