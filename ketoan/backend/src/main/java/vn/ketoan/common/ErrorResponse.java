package vn.ketoan.common;

import java.util.Map;

/** Định dạng lỗi thống nhất trả về cho giao diện. */
public record ErrorResponse(String code, String message, Map<String, String> fields) {

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, null);
    }
}
