package com.mukies.enrollment.professor;

import com.mukies.enrollment.common.PageQuery;
import com.mukies.enrollment.common.PageResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProfessorService {

    private final ProfessorRepository professors;

    ProfessorService(ProfessorRepository professors) {
        this.professors = professors;
    }

    public PageResponse<ProfessorResponse> findAll(PageQuery query) {
        return PageResponse.of(professors.findAll(query.toPageable()), ProfessorResponse::of);
    }
}
