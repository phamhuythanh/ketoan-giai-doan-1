package vn.ketoan.security;

import java.io.Serializable;
import java.util.UUID;

/**
 * Thông tin tối thiểu lưu trong phiên đăng nhập. Quyền, trạng thái khóa... luôn được đọc lại
 * từ CSDL ở mỗi request để thu hồi quyền có hiệu lực ngay.
 */
public record AppPrincipal(UUID id, String username) implements Serializable {
}
