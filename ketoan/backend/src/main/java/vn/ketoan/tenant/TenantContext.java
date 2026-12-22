package vn.ketoan.tenant;

import java.util.UUID;

import vn.ketoan.security.Role;

/**
 * Thông tin người dùng / công ty đang làm việc của request hiện tại.
 * Được đặt bởi {@link vn.ketoan.security.TenantFilter} và luôn được xóa khi request kết thúc.
 */
public final class TenantContext {

    /**
     * @param companyId công ty đang chọn (null nếu chưa chọn)
     * @param role      vai trò của người dùng trong công ty đang chọn (null nếu chưa chọn)
     */
    public record State(UUID userId, String username, boolean systemAdmin, UUID companyId, Role role) {
    }

    private static final ThreadLocal<State> CURRENT = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void set(State state) {
        CURRENT.set(state);
    }

    public static State get() {
        return CURRENT.get();
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static UUID companyId() {
        State s = CURRENT.get();
        return s == null ? null : s.companyId();
    }
}
