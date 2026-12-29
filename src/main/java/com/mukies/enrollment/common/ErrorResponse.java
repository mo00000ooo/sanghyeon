package com.mukies.enrollment.common;

import com.fasterxml.jackson.annotation.JsonInclude;

/** detail은 요청의 어느 값이 왜 잘못되었는지 알릴 때만 들어 있다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String code, String message, String detail) {

    static ErrorResponse of(ErrorCode code) {
        return of(code, null);
    }

    static ErrorResponse of(ErrorCode code, String detail) {
        return new ErrorResponse(code.name(), code.message(), detail);
    }
}
