package com.mukies.enrollment.common;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * 목록 조회의 page, size 파라미터. 컨트롤러에서 {@code @Valid PageQuery}로 받는다.
 * page에 상한이 없으면 page × size가 int 범위를 넘어 500 오류가 난다.
 */
public record PageQuery(
        @Min(value = 0, message = "0 이상이어야 합니다.")
        @Max(value = 1_000_000, message = "1000000 이하여야 합니다.")
        Integer page,

        @Min(value = 1, message = "1 이상이어야 합니다.")
        @Max(value = 1000, message = "1000 이하여야 합니다.")
        Integer size) {

    public PageQuery {
        page = page == null ? 0 : page;
        size = size == null ? 50 : size;
    }

    public Pageable toPageable() {
        return PageRequest.of(page, size, Sort.by("id"));
    }
}
