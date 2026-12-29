package com.mukies.enrollment.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler
    ResponseEntity<Object> handle(ApiException e) {
        return respond(e.code());
    }

    /** 락이나 DB 연결을 정해진 시간 안에 얻지 못한 경우다(Q-09). */
    @ExceptionHandler({PessimisticLockingFailureException.class, CannotCreateTransactionException.class})
    ResponseEntity<Object> handleBusy(Exception e) {
        log.warn("대기 시간 초과: {}", e.getMessage());
        return ResponseEntity.status(ErrorCode.SERVER_BUSY.status())
                .header(HttpHeaders.RETRY_AFTER, "1")
                .body(ErrorResponse.of(ErrorCode.SERVER_BUSY));
    }

    @ExceptionHandler
    ResponseEntity<Object> handleUnexpected(Exception e) {
        log.error("처리하지 못한 오류", e);
        return respond(ErrorCode.INTERNAL_ERROR);
    }

    /** 스프링이 판단한 오류(잘못된 형식, 없는 주소 등)도 같은 형식으로 응답한다. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ErrorCode code = switch (status.value()) {
            case 404 -> ErrorCode.NOT_FOUND;
            case 500 -> ErrorCode.INTERNAL_ERROR;
            default -> ErrorCode.INVALID_REQUEST;
        };
        if (code == ErrorCode.INTERNAL_ERROR) {
            log.error("처리하지 못한 오류", e);
        }
        return ResponseEntity.status(status).headers(headers).body(ErrorResponse.of(code));
    }

    private ResponseEntity<Object> respond(ErrorCode code) {
        return ResponseEntity.status(code.status()).body(ErrorResponse.of(code));
    }
}
