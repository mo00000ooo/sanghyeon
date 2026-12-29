package com.mukies.enrollment.common;

/** 요청을 거절할 때 던진다. 트랜잭션이 되돌려지므로 거절된 요청은 데이터를 바꾸지 않는다(I-07). */
public class ApiException extends RuntimeException {

    private final ErrorCode code;

    public ApiException(ErrorCode code) {
        super(code.message());
        this.code = code;
    }

    public ErrorCode code() {
        return code;
    }
}
