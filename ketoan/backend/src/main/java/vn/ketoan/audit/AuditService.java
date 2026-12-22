package vn.ketoan.audit;

import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import vn.ketoan.tenant.TenantContext;

/**
 * Ghi nhật ký thao tác. Bảng audit_log chỉ cho ghi thêm (không sửa / xóa được, kể cả chủ CSDL).
 * Khi gọi trong một giao dịch, nhật ký được ghi cùng giao dịch với thay đổi dữ liệu
 * (thay đổi bị hủy thì nhật ký cũng bị hủy, không có nhật ký "ma").
 * KHÔNG BAO GIỜ ghi mật khẩu, mã OTP, khóa bí mật vào nhật ký.
 */
@Service
public class AuditService {

    private static final String INSERT_SQL = "INSERT INTO audit_log (user_id, username, company_id, action, entity, "
            + "entity_id, detail, ip) VALUES (?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?)";

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public AuditService(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    /** Nhật ký gắn với công ty đang làm việc (bắt buộc đã chọn công ty). */
    public void log(String action, String entity, Object entityId, Map<String, ?> detail) {
        TenantContext.State s = TenantContext.get();
        UUID userId = s == null ? null : s.userId();
        String username = s == null ? null : s.username();
        UUID companyId = s == null ? null : s.companyId();
        insert(userId, username, companyId, action, entity, entityId, detail);
    }

    /** Nhật ký hệ thống (đăng nhập, quản trị người dùng / công ty...), không gắn công ty. */
    public void logSystem(String action, UUID userId, String username, String entity, Object entityId,
                          Map<String, ?> detail) {
        insert(userId, username, null, action, entity, entityId, detail);
    }

    private void insert(UUID userId, String username, UUID companyId, String action, String entity,
                        Object entityId, Map<String, ?> detail) {
        jdbc.update(INSERT_SQL,
                userId,
                truncate(username, 50),
                companyId,
                truncate(action, 50),
                truncate(entity, 50),
                entityId == null ? null : truncate(entityId.toString(), 50),
                toJson(detail),
                truncate(clientIp(), 45));
    }

    private String toJson(Map<String, ?> detail) {
        if (detail == null || detail.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(detail);
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private static String clientIp() {
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs instanceof ServletRequestAttributes sra) {
            HttpServletRequest request = sra.getRequest();
            return request.getRemoteAddr();
        }
        return null;
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
