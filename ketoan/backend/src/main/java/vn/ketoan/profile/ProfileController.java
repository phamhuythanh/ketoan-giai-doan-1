package vn.ketoan.profile;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;
import vn.ketoan.security.CryptoService;
import vn.ketoan.security.LoginRateLimiter;
import vn.ketoan.security.PasswordPolicy;
import vn.ketoan.security.PermissionService;
import vn.ketoan.security.TotpService;
import vn.ketoan.tenant.TenantContext;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/** Hồ sơ cá nhân: đổi mật khẩu, bật / tắt xác thực 2 lớp (OTP). Mọi thao tác nhạy cảm đều yêu cầu nhập lại mật khẩu. */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    public record ChangePasswordRequest(
            @NotBlank(message = "Vui lòng nhập mật khẩu hiện tại") @Size(max = 128) String currentPassword,
            @NotBlank(message = "Vui lòng nhập mật khẩu mới") @Size(max = 128) String newPassword) {
    }

    public record PasswordConfirm(@NotBlank(message = "Vui lòng nhập mật khẩu") @Size(max = 128) String password) {
    }

    public record CodeRequest(@NotBlank @Pattern(regexp = "\\d{6}", message = "Mã xác thực gồm 6 chữ số") String code) {
    }

    public record DisableTotpRequest(@NotBlank @Size(max = 128) String password,
                                     @NotBlank @Pattern(regexp = "\\d{6}", message = "Mã xác thực gồm 6 chữ số") String code) {
    }

    public record TotpSetup(String secret, String otpauthUri) {
    }

    private static final String ISSUER = "KeToan";

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PermissionService permissions;
    private final TotpService totp;
    private final CryptoService crypto;
    private final AuditService audit;
    private final LoginRateLimiter rateLimiter;

    public ProfileController(AppUserRepository users, PasswordEncoder passwordEncoder, PermissionService permissions,
                             TotpService totp, CryptoService crypto, AuditService audit, LoginRateLimiter rateLimiter) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.permissions = permissions;
        this.totp = totp;
        this.crypto = crypto;
        this.audit = audit;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/password")
    @Transactional
    public Map<String, Object> changePassword(@Valid @RequestBody ChangePasswordRequest body, HttpServletRequest request) {
        AppUser user = currentUser(request);
        verifyPassword(user, body.currentPassword());
        List<String> errors = PasswordPolicy.violations(body.newPassword(), user.getUsername());
        if (!errors.isEmpty()) {
            throw ApiException.badRequest("MAT_KHAU_YEU", String.join("; ", errors));
        }
        if (passwordEncoder.matches(body.newPassword(), user.getPasswordHash())) {
            throw ApiException.badRequest("MAT_KHAU_TRUNG", "Mật khẩu mới phải khác mật khẩu hiện tại");
        }
        user.setPasswordHash(passwordEncoder.encode(body.newPassword()));
        user.setMustChangePassword(false);
        user.setPasswordChangedAt(Instant.now());
        audit.logSystem("DOI_MAT_KHAU", user.getId(), user.getUsername(), "app_user", user.getId(), Map.of());
        return Map.of("ok", true);
    }

    /** Bước 1: tạo khóa bí mật mới (chưa bật). Trả về khóa để hiển thị mã QR một lần duy nhất. */
    @PostMapping("/2fa/setup")
    @Transactional
    public TotpSetup setupTotp(@Valid @RequestBody PasswordConfirm body, HttpServletRequest request) {
        AppUser user = currentUser(request);
        verifyPassword(user, body.password());
        if (user.isTotpEnabled()) {
            throw ApiException.conflict("DA_BAT_2FA", "Xác thực 2 lớp đang bật. Tắt trước nếu muốn cài lại.");
        }
        String secret = totp.newSecret();
        user.setTotpSecretEnc(crypto.encrypt(secret));
        user.setTotpLastStep(0);
        return new TotpSetup(secret, totp.otpauthUri(ISSUER, user.getUsername(), secret));
    }

    /** Bước 2: nhập mã từ ứng dụng xác thực để xác nhận và bật. */
    @PostMapping("/2fa/enable")
    @Transactional
    public Map<String, Object> enableTotp(@Valid @RequestBody CodeRequest body, HttpServletRequest request) {
        AppUser user = currentUser(request);
        if (user.isTotpEnabled() || user.getTotpSecretEnc() == null) {
            throw ApiException.badRequest("CHUA_CAI_2FA", "Vui lòng bắt đầu cài đặt xác thực 2 lớp trước");
        }
        long step = totp.verify(crypto.decrypt(user.getTotpSecretEnc()), body.code(), user.getTotpLastStep());
        if (step < 0) {
            throw ApiException.badRequest("OTP_SAI", "Mã xác thực không đúng");
        }
        user.setTotpEnabled(true);
        user.setTotpLastStep(step);
        audit.logSystem("BAT_2FA", user.getId(), user.getUsername(), "app_user", user.getId(), Map.of());
        return Map.of("ok", true);
    }

    @PostMapping("/2fa/disable")
    @Transactional
    public Map<String, Object> disableTotp(@Valid @RequestBody DisableTotpRequest body, HttpServletRequest request) {
        AppUser user = currentUser(request);
        verifyPassword(user, body.password());
        if (!user.isTotpEnabled()) {
            throw ApiException.badRequest("CHUA_BAT_2FA", "Xác thực 2 lớp chưa bật");
        }
        long step = totp.verify(crypto.decrypt(user.getTotpSecretEnc()), body.code(), user.getTotpLastStep());
        if (step < 0) {
            throw ApiException.badRequest("OTP_SAI", "Mã xác thực không đúng");
        }
        user.setTotpEnabled(false);
        user.setTotpSecretEnc(null);
        user.setTotpLastStep(0);
        audit.logSystem("TAT_2FA", user.getId(), user.getUsername(), "app_user", user.getId(), Map.of());
        return Map.of("ok", true);
    }

    private AppUser currentUser(HttpServletRequest request) {
        TenantContext.State state = permissions.current();
        if (!rateLimiter.tryAcquire("profile:" + state.userId())) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "QUA_NHIEU_LAN_THU",
                    "Bạn thử quá nhiều lần, vui lòng đợi 1 phút rồi thử lại");
        }
        return users.findById(state.userId()).orElseThrow(ApiException::unauthorized);
    }

    private void verifyPassword(AppUser user, String password) {
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.badRequest("SAI_MAT_KHAU", "Mật khẩu hiện tại không đúng");
        }
    }
}
