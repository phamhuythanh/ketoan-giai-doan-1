package vn.ketoan.security;

import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import vn.ketoan.common.ApiException;
import vn.ketoan.tenant.TenantContext;

/**
 * Kiểm tra quyền ở phía máy chủ cho MỌI thao tác. Không dựa vào việc giao diện ẩn nút.
 */
@Service
public class PermissionService {

    public TenantContext.State current() {
        TenantContext.State state = TenantContext.get();
        if (state == null) {
            throw ApiException.unauthorized();
        }
        return state;
    }

    /** Bắt buộc đã chọn công ty; trả về mã công ty đang làm việc. */
    public UUID requireCompany() {
        TenantContext.State state = current();
        if (state.companyId() == null || state.role() == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CHUA_CHON_CONG_TY", "Vui lòng chọn công ty làm việc");
        }
        return state.companyId();
    }

    /** Bắt buộc có quyền trong công ty đang chọn; trả về mã công ty. */
    public UUID require(Permission permission) {
        UUID companyId = requireCompany();
        if (!current().role().has(permission)) {
            throw ApiException.forbidden();
        }
        return companyId;
    }

    public void requireSystemAdmin() {
        if (!current().systemAdmin()) {
            throw ApiException.forbidden();
        }
    }
}
