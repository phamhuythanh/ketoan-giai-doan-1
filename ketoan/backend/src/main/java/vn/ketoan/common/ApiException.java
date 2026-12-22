package vn.ketoan.common;

import org.springframework.http.HttpStatus;

/**
 * Lỗi nghiệp vụ trả về cho người dùng. Thông báo phải là câu tiếng Việt an toàn để hiển thị
 * (không chứa chi tiết kỹ thuật, câu SQL, stack trace...).
 */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static ApiException badRequest(String code, String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    public static ApiException conflict(String code, String message) {
        return new ApiException(HttpStatus.CONFLICT, code, message);
    }

    public static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "KHONG_TIM_THAY", "Không tìm thấy dữ liệu");
    }

    public static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "KHONG_CO_QUYEN", "Bạn không có quyền thực hiện thao tác này");
    }

    public static ApiException unauthorized() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "CHUA_DANG_NHAP", "Bạn chưa đăng nhập");
    }
}
