package com.mukies.enrollment.common;

import org.springframework.http.HttpStatus;

public enum ErrorCode {
    INVALID_REQUEST(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다."),

    NOT_FOUND(HttpStatus.NOT_FOUND, "요청한 주소를 찾을 수 없습니다."),
    STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "학생을 찾을 수 없습니다."),
    COURSE_NOT_FOUND(HttpStatus.NOT_FOUND, "강좌를 찾을 수 없습니다."),
    DEPARTMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "학과를 찾을 수 없습니다."),
    ENROLLMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "신청한 강좌가 아닙니다."),

    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 메서드입니다."),
    UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "본문은 application/json이어야 합니다."),

    ALREADY_ENROLLED(HttpStatus.CONFLICT, "이미 신청한 강좌입니다."),
    CREDIT_LIMIT_EXCEEDED(HttpStatus.CONFLICT, "최대 18학점까지 신청할 수 있습니다."),
    SCHEDULE_CONFLICT(HttpStatus.CONFLICT, "이미 신청한 강좌와 강의 시간이 겹칩니다."),
    COURSE_FULL(HttpStatus.CONFLICT, "정원이 마감되었습니다."),

    SERVER_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "신청이 몰려 처리하지 못했습니다. 잠시 후 다시 시도해 주세요."),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류가 발생했습니다.");

    private final HttpStatus status;
    private final String message;

    ErrorCode(HttpStatus status, String message) {
        this.status = status;
        this.message = message;
    }

    public HttpStatus status() {
        return status;
    }

    public String message() {
        return message;
    }
}
