package vn.ketoan.auth;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ApiException;
import vn.ketoan.company.Company;
import vn.ketoan.company.CompanyRepository;
import vn.ketoan.company.Membership;
import vn.ketoan.company.MembershipRepository;
import vn.ketoan.security.CryptoService;
import vn.ketoan.security.TotpService;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/**
 * Xác thực người dùng:
 * - Cùng một thông báo lỗi cho mọi trường hợp (sai tên, sai mật khẩu, bị khóa) để không lộ tài khoản nào tồn tại.
 * - Vẫn chạy so khớp băm khi tài khoản không tồn tại để thời gian phản hồi như nhau.
 * - Sai mật khẩu / OTP quá số lần cho phép thì tạm khóa tài khoản.
 */
@Service
public class AuthService {

    public record PasswordCheck(UUID userId, String username, boolean totpRequired) {
    }

    private static final String GENERIC_FAIL = "Tên đăng nhập hoặc mật khẩu không đúng, hoặc tài khoản đang bị tạm khóa";

    private final AppUserRepository users;
    private final MembershipRepository memberships;
    private final CompanyRepository companies;
    private final PasswordEncoder passwordEncoder;
    private final TotpService totp;
    private final CryptoService crypto;
    private final AuditService audit;
    private final int maxFailed;
    private final int lockMinutes;
    private final String dummyHash;

    public AuthService(AppUserRepository users, MembershipRepository memberships, CompanyRepository companies,
                       PasswordEncoder passwordEncoder, TotpService totp, CryptoService crypto, AuditService audit,
                       @Value("${app.security.max-failed-logins:5}") int maxFailed,
                       @Value("${app.security.lock-minutes:15}") int lockMinutes) {
        this.users = users;
        this.memberships = memberships;
        this.companies = companies;
        this.passwordEncoder = passwordEncoder;
        this.totp = totp;
        this.crypto = crypto;
        this.audit = audit;
        this.maxFailed = maxFailed;
        this.lockMinutes = lockMinutes;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-constant-time");
    }

    @Transactional(noRollbackFor = ApiException.class)
    public PasswordCheck checkPassword(String rawUsername, String password) {
        String username = rawUsername == null ? "" : rawUsername.trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByUsername(username).orElse(null);
        Instant now = Instant.now();

        if (user == null || !user.isActive()) {
            passwordEncoder.matches(password, dummyHash);
            audit.logSystem("DANG_NHAP_THAT_BAI", user == null ? null : user.getId(), username, null, null,
                    Map.of("lyDo", user == null ? "KHONG_TON_TAI" : "DA_VO_HIEU_HOA"));
            throw fail();
        }
        if (user.isLocked(now)) {
            passwordEncoder.matches(password, dummyHash);
            audit.logSystem("DANG_NHAP_THAT_BAI", user.getId(), username, null, null, Map.of("lyDo", "DANG_BI_KHOA"));
            throw fail();
        }
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            registerFailure(user, now, "SAI_MAT_KHAU");
            throw fail();
        }
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        return new PasswordCheck(user.getId(), user.getUsername(), user.isTotpEnabled());
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void verifyOtp(UUID userId, String code) {
        AppUser user = users.findById(userId).orElseThrow(ApiException::unauthorized);
        Instant now = Instant.now();
        if (!user.isActive() || user.isLocked(now) || !user.isTotpEnabled() || user.getTotpSecretEnc() == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_SAI", "Mã xác thực không đúng");
        }
        String secret = crypto.decrypt(user.getTotpSecretEnc());
        long step = totp.verify(secret, code, user.getTotpLastStep());
        if (step < 0) {
            registerFailure(user, now, "SAI_OTP");
            throw new ApiException(HttpStatus.UNAUTHORIZED, "OTP_SAI", "Mã xác thực không đúng");
        }
        user.setTotpLastStep(step);
        user.setFailedAttempts(0);
    }

    /** Ghi nhật ký đăng nhập thành công; nếu người dùng chỉ thuộc 1 công ty thì trả về công ty đó để chọn sẵn. */
    @Transactional
    public UUID afterLogin(UUID userId, String username) {
        audit.logSystem("DANG_NHAP", userId, username, null, null, Map.of());
        List<Membership> list = memberships.findByUserId(userId);
        if (list.size() == 1) {
            UUID companyId = list.get(0).getCompanyId();
            return companies.findById(companyId).filter(Company::isActive).map(Company::getId).orElse(null);
        }
        return null;
    }

    private void registerFailure(AppUser user, Instant now, String reason) {
        int attempts = user.getFailedAttempts() + 1;
        if (attempts >= maxFailed) {
            user.setFailedAttempts(0);
            user.setLockedUntil(now.plus(lockMinutes, ChronoUnit.MINUTES));
            audit.logSystem("TAM_KHOA_TAI_KHOAN", user.getId(), user.getUsername(), "app_user", user.getId(),
                    Map.of("lyDo", reason, "soPhut", lockMinutes));
        } else {
            user.setFailedAttempts(attempts);
        }
        audit.logSystem("DANG_NHAP_THAT_BAI", user.getId(), user.getUsername(), null, null, Map.of("lyDo", reason));
    }

    private static ApiException fail() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "DANG_NHAP_THAT_BAI", GENERIC_FAIL);
    }
}
