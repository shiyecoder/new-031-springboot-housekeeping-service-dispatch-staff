package com.housekeeping.common;

/**
 * 业务异常：抛出后由 GlobalExceptionHandler 转成 HTTP 4xx + 明确 message。
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(400, message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
