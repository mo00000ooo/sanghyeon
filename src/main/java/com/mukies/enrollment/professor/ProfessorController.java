package com.mukies.enrollment.professor;

import com.mukies.enrollment.common.PageQuery;
import com.mukies.enrollment.common.PageResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProfessorController {

    private final ProfessorService service;

    ProfessorController(ProfessorService service) {
        this.service = service;
    }

    @GetMapping("/professors")
    public PageResponse<ProfessorResponse> findAll(@Valid PageQuery query) {
        return service.findAll(query);
    }
}
