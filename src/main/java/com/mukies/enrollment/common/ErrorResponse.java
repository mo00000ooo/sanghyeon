package com.mukies.enrollment.common;

public record ErrorResponse(String code, String message) {

    static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code.name(), code.message());
    }
}
