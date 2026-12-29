package com.mukies.enrollment.common;

import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String NOT_INTEGER = "정수여야 합니다.";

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
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            case 415 -> ErrorCode.UNSUPPORTED_MEDIA_TYPE;
            case 500 -> ErrorCode.INTERNAL_ERROR;
            default -> ErrorCode.INVALID_REQUEST;
        };
        if (code == ErrorCode.INTERNAL_ERROR) {
            log.error("처리하지 못한 오류", e);
        }
        return ResponseEntity.status(status).headers(headers).body(ErrorResponse.of(code, detail(e)));
    }

    /** 이 API의 파라미터와 필드는 모두 정수이므로, 값을 바꾸지 못했다면 정수가 아닌 것이다. */
    private static String detail(Exception e) {
        return switch (e) {
            case BindException bind -> bind.getFieldErrors().stream()
                    .map(error -> error.getField() + ": "
                            + (error.isBindingFailure() ? NOT_INTEGER : error.getDefaultMessage()))
                    .sorted()
                    .collect(Collectors.joining(", "));
            case MethodArgumentTypeMismatchException mismatch -> mismatch.getName() + ": " + NOT_INTEGER;
            case HttpMessageNotReadableException unreadable -> "본문이 올바른 JSON이 아니거나 값의 형식이 다릅니다.";
            default -> null;
        };
    }

    private ResponseEntity<Object> respond(ErrorCode code) {
        return ResponseEntity.status(code.status()).body(ErrorResponse.of(code));
    }
}
