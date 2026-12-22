package vn.ketoan.audit;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.security.Permission;
import vn.ketoan.security.PermissionService;

/** Xem nhật ký thao tác. RLS trong CSDL bảo đảm chỉ thấy nhật ký của công ty đang chọn. */
@RestController
public class AuditController {

    public record AuditRow(long id, Instant at, String username, String action, String entity, String entityId,
                           String detail, String ip) {
    }

    public record AuditPage(List<AuditRow> rows, int page, int size, boolean hasMore) {
    }

    private static final RowMapper<AuditRow> MAPPER = (rs, i) -> new AuditRow(
            rs.getLong("id"),
            rs.getTimestamp("at").toInstant(),
            rs.getString("username"),
            rs.getString("action"),
            rs.getString("entity"),
            rs.getString("entity_id"),
            rs.getString("detail"),
            rs.getString("ip"));

    private final JdbcTemplate jdbc;
    private final PermissionService permissions;

    public AuditController(JdbcTemplate jdbc, PermissionService permissions) {
        this.jdbc = jdbc;
        this.permissions = permissions;
    }

    /** Nhật ký của công ty đang chọn. */
    @GetMapping("/api/audit")
    @Transactional(readOnly = true)
    public AuditPage companyAudit(@RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "50") int size) {
        UUID companyId = permissions.require(Permission.NHAT_KY_XEM);
        return query("company_id = ?", companyId, page, size);
    }

    /** Nhật ký hệ thống (đăng nhập, quản trị). Chỉ quản trị hệ thống. */
    @GetMapping("/api/admin/audit")
    @Transactional(readOnly = true)
    public AuditPage systemAudit(@RequestParam(defaultValue = "0") int page,
                                 @RequestParam(defaultValue = "50") int size) {
        permissions.requireSystemAdmin();
        return query("company_id IS NULL", null, page, size);
    }

    private AuditPage query(String where, UUID companyId, int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 200));
        int safePage = Math.max(0, Math.min(page, 100_000));
        String sql = "SELECT id, at, username, action, entity, entity_id, detail::text AS detail, ip FROM audit_log WHERE "
                + where + " ORDER BY at DESC, id DESC LIMIT ? OFFSET ?";
        List<AuditRow> rows = companyId == null
                ? jdbc.query(sql, MAPPER, safeSize + 1, (long) safePage * safeSize)
                : jdbc.query(sql, MAPPER, companyId, safeSize + 1, (long) safePage * safeSize);
        boolean hasMore = rows.size() > safeSize;
        return new AuditPage(hasMore ? rows.subList(0, safeSize) : rows, safePage, safeSize, hasMore);
    }
}
