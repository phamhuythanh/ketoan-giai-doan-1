package vn.ketoan.security;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/** Vai trò của người dùng trong một công ty, kèm danh sách quyền. */
public enum Role {

    QUAN_TRI_CONG_TY("Quản trị công ty",
            EnumSet.of(Permission.THANH_VIEN_QUAN_LY, Permission.NHAT_KY_XEM, Permission.NAM_TAI_CHINH_XEM)),
    KE_TOAN_TRUONG("Kế toán trưởng", EnumSet.allOf(Permission.class)),
    KE_TOAN_VIEN("Kế toán viên", EnumSet.of(Permission.NAM_TAI_CHINH_XEM)),
    GIAM_DOC("Giám đốc", EnumSet.of(Permission.NAM_TAI_CHINH_XEM, Permission.NHAT_KY_XEM)),
    CHI_XEM("Chỉ xem", EnumSet.of(Permission.NAM_TAI_CHINH_XEM));

    private final String displayName;
    private final Set<Permission> permissions;

    Role(String displayName, Set<Permission> permissions) {
        this.displayName = displayName;
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public String getDisplayName() {
        return displayName;
    }

    public Set<Permission> getPermissions() {
        return permissions;
    }

    public boolean has(Permission permission) {
        return permissions.contains(permission);
    }
}
