package com.taskflow.common.exception;

import com.taskflow.common.ErrorCode;
import com.taskflow.common.R;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<R<Void>> handleBusinessException(BusinessException exception) {
        return respond(exception.getErrorCode(), exception.getMessage());
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<R<Void>> handleConstraintViolation(ConstraintViolationException exception) {
        return respond(ErrorCode.BAD_REQUEST, ErrorCode.BAD_REQUEST.message());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<R<Void>> handleAuthenticationException(AuthenticationException exception) {
        return respond(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.message());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<R<Void>> handleAccessDeniedException(AccessDeniedException exception) {
        return respond(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.message());
    }

    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<R<Void>> handleDuplicateKey(DuplicateKeyException exception) {
        return respond(ErrorCode.CONFLICT, ErrorCode.CONFLICT.message());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<R<Void>> handleUnexpectedException(Exception exception) {
        log.error("Unexpected request failure", exception);
        return respond(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.message());
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("Request failed with status {}", status.value(), exception);
        }
        return super.handleExceptionInternal(exception, R.error(status.value(), messageFor(exception, status)),
                headers, status, request);
    }

    private static String messageFor(Exception exception, HttpStatusCode status) {
        if (exception instanceof MethodArgumentNotValidException validationException) {
            var fieldError = validationException.getBindingResult().getFieldError();
            if (fieldError != null) {
                return fieldError.getField() + " " + fieldError.getDefaultMessage();
            }
        }
        if (exception instanceof HttpMessageNotReadableException) {
            return "请求体缺失或 JSON 格式有误";
        }
        return switch (status.value()) {
            case 400 -> ErrorCode.BAD_REQUEST.message();
            case 401 -> ErrorCode.UNAUTHORIZED.message();
            case 403 -> ErrorCode.FORBIDDEN.message();
            case 404 -> ErrorCode.NOT_FOUND.message();
            case 405 -> "请求方法不受支持";
            case 406 -> "无法返回所请求的响应格式";
            case 409 -> ErrorCode.CONFLICT.message();
            case 415 -> "请求体格式不受支持";
            default -> status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR.message() : "请求处理失败";
        };
    }

    private static ResponseEntity<R<Void>> respond(ErrorCode errorCode, String message) {
        HttpStatus status = errorCode.status();
        return ResponseEntity.status(status).body(R.error(status.value(), message));
    }
}
