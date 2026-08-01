package com.carecompanion.common.exception;

import com.carecompanion.common.api.R;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public R<?> business(BusinessException e) {
        return R.fail(e.getMessage());
    }

    @ExceptionHandler(BindException.class)
    public R<?> bind(BindException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .findFirst().map(err -> err.getDefaultMessage()).orElse("参数错误");
        return R.fail(msg);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public R<?> denied(AccessDeniedException e) {
        return R.fail(403, "无权限");
    }

    @ExceptionHandler(Exception.class)
    public R<?> other(Exception e) {
        log.error("系统异常", e);
        return R.fail(500, "系统繁忙，请稍后重试");
    }
}
