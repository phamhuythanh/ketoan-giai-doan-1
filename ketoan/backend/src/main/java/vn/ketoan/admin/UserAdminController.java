package vn.ketoan.admin;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;
import vn.ketoan.security.PasswordPolicy;
import vn.ketoan.security.PermissionService;
import vn.ketoan.tenant.TenantContext;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/**
 * Quản trị hệ thống: tài khoản người dùng.
 * Mật khẩu tạm chỉ hiển thị một lần cho quản trị viên; người dùng bắt buộc đổi khi đăng nhập lần đầu.
 */
@RestController
@RequestMapping("/api/admin/users")
public class UserAdminController {

    public record UserDto(UUID id, String username, String fullName, String email, boolean systemAdmin,
                          boolean active, boolean locked, boolean totpEnabled, boolean mustChangePassword) {
        static UserDto of(AppUser u) {
            return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.isSystemAdmin(),
                    u.isActive(), u.isLocked(Instant.now()), u.isTotpEnabled(), u.isMustChangePassword());
        }
    }

    public record CreateUserRequest(
            @NotBlank(message = "Vui lòng nhập tên đăng nhập")
            @Pattern(regexp = "[A-Za-z0-9._-]{3,50}", message = "Tên đăng nhập 3-50 ký tự: chữ không dấu, số, . _ -")
            String username,
            @NotBlank(message = "Vui lòng nhập họ tên") @Size(max = 150) String fullName,
            @Email(message = "Email không hợp lệ") @Size(max = 150) String email,
            boolean systemAdmin) {
    }

    public record UpdateUserRequest(
            @NotBlank(message = "Vui lòng nhập họ tên") @Size(max = 150) String fullName,
            @Email(message = "Email không hợp lệ") @Size(max = 150) String email,
            @NotNull Boolean active,
            @NotNull Boolean systemAdmin) {
    }

    /** Mật khẩu tạm trả về đúng một lần. */
    public record TempPassword(UserDto user, String temporaryPassword) {
    }

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PermissionService permissions;
    private final AuditService audit;

    public UserAdminController(AppUserRepository users, PasswordEncoder passwordEncoder,
                               PermissionService permissions, AuditService audit) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.permissions = permissions;
        this.audit = audit;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<UserDto> list() {
        permissions.requireSystemAdmin();
        return users.findAllByOrderByUsernameAsc().stream().map(UserDto::of).toList();
    }

    @PostMapping
    @Transactional
    public TempPassword create(@Valid @RequestBody CreateUserRequest body) {
        permissions.requireSystemAdmin();
        String username = body.username().trim().toLowerCase(Locale.ROOT);
        if (users.existsByUsername(username)) {
            throw ApiException.conflict("TRUNG_TEN", "Tên đăng nhập đã tồn tại");
        }
        String temp = PasswordPolicy.generateTemporary();
        AppUser user = new AppUser(username, body.fullName().trim(), blankToNull(body.email()),
                passwordEncoder.encode(temp), body.systemAdmin());
        users.save(user);
        log("TAO_NGUOI_DUNG", user, Map.of("quanTriHeThong", user.isSystemAdmin()));
        return new TempPassword(UserDto.of(user), temp);
    }

    @PutMapping("/{id}")
    @Transactional
    public UserDto update(@PathVariable UUID id, @Valid @RequestBody UpdateUserRequest body) {
        TenantContext.State me = permissions.current();
        permissions.requireSystemAdmin();
        AppUser user = users.findById(id).orElseThrow(ApiException::notFound);
        if (user.getId().equals(me.userId()) && (!body.active() || !body.systemAdmin())) {
            throw ApiException.badRequest("KHONG_TU_KHOA",
                    "Không thể tự vô hiệu hóa hoặc tự bỏ quyền quản trị của chính mình");
        }
        user.setFullName(body.fullName().trim());
        user.setEmail(blankToNull(body.email()));
        user.setActive(body.active());
        user.setSystemAdmin(body.systemAdmin());
        log("SUA_NGUOI_DUNG", user, Map.of("hoatDong", user.isActive(), "quanTriHeThong", user.isSystemAdmin()));
        return UserDto.of(user);
    }

    @PostMapping("/{id}/reset-password")
    @Transactional
    public TempPassword resetPassword(@PathVariable UUID id) {
        permissions.requireSystemAdmin();
        AppUser user = users.findById(id).orElseThrow(ApiException::notFound);
        String temp = PasswordPolicy.generateTemporary();
        user.setPasswordHash(passwordEncoder.encode(temp));
        user.setMustChangePassword(true);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        log("CAP_LAI_MAT_KHAU", user, Map.of());
        return new TempPassword(UserDto.of(user), temp);
    }

    @PostMapping("/{id}/unlock")
    @Transactional
    public UserDto unlock(@PathVariable UUID id) {
        permissions.requireSystemAdmin();
        AppUser user = users.findById(id).orElseThrow(ApiException::notFound);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        log("MO_KHOA_TAI_KHOAN", user, Map.of());
        return UserDto.of(user);
    }

    /** Tắt xác thực 2 lớp khi người dùng mất điện thoại. */
    @PostMapping("/{id}/reset-2fa")
    @Transactional
    public UserDto reset2fa(@PathVariable UUID id) {
        permissions.requireSystemAdmin();
        AppUser user = users.findById(id).orElseThrow(ApiException::notFound);
        user.setTotpEnabled(false);
        user.setTotpSecretEnc(null);
        user.setTotpLastStep(0);
        log("XOA_2FA", user, Map.of());
        return UserDto.of(user);
    }

    private void log(String action, AppUser target, Map<String, ?> detail) {
        TenantContext.State s = permissions.current();
        Map<String, Object> d = new java.util.LinkedHashMap<>(detail);
        d.put("taiKhoan", target.getUsername());
        audit.logSystem(action, s.userId(), s.username(), "app_user", target.getId(), d);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
