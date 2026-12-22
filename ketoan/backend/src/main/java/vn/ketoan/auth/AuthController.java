package vn.ketoan.auth;

import java.io.Serializable;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import vn.ketoan.common.ApiException;
import vn.ketoan.security.AppPrincipal;
import vn.ketoan.security.LoginRateLimiter;
import vn.ketoan.security.TenantFilter;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String SESSION_PENDING_OTP = "KETOAN_PENDING_OTP";
    private static final int OTP_MAX_ATTEMPTS = 5;
    private static final long OTP_TIMEOUT_SECONDS = 300;

    public record LoginRequest(
            @NotBlank(message = "Vui lòng nhập tên đăng nhập") @Size(max = 50) String username,
            @NotBlank(message = "Vui lòng nhập mật khẩu") @Size(max = 128) String password) {
    }

    public record OtpRequest(
            @NotBlank @Pattern(regexp = "\\d{6}", message = "Mã xác thực gồm 6 chữ số") String code) {
    }

    public record LoginResponse(boolean otpRequired) {
    }

    /** Trạng thái chờ nhập OTP, lưu trong phiên (chưa đăng nhập). */
    record PendingOtp(UUID userId, String username, Instant expiresAt, int attempts) implements Serializable {
        PendingOtp withAttempt() {
            return new PendingOtp(userId, username, expiresAt, attempts + 1);
        }
    }

    private final AuthService authService;
    private final LoginRateLimiter rateLimiter;
    private final SecurityContextRepository contextRepository;

    public AuthController(AuthService authService, LoginRateLimiter rateLimiter,
                          SecurityContextRepository contextRepository) {
        this.authService = authService;
        this.rateLimiter = rateLimiter;
        this.contextRepository = contextRepository;
    }

    /** Lấy mã CSRF (đồng thời đặt cookie XSRF-TOKEN). Giao diện gọi khi khởi động. */
    @GetMapping("/csrf")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken());
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
                               HttpServletResponse response) {
        limit("login:" + request.getRemoteAddr());
        AuthService.PasswordCheck check = authService.checkPassword(body.username(), body.password());
        if (check.totpRequired()) {
            HttpSession session = request.getSession(true);
            request.changeSessionId();
            session.setAttribute(SESSION_PENDING_OTP, new PendingOtp(check.userId(), check.username(),
                    Instant.now().plusSeconds(OTP_TIMEOUT_SECONDS), 0));
            return new LoginResponse(true);
        }
        completeLogin(check.userId(), check.username(), request, response);
        return new LoginResponse(false);
    }

    @PostMapping("/otp")
    public LoginResponse otp(@Valid @RequestBody OtpRequest body, HttpServletRequest request,
                             HttpServletResponse response) {
        limit("otp:" + request.getRemoteAddr());
        HttpSession session = request.getSession(false);
        PendingOtp pending = session == null ? null
                : session.getAttribute(SESSION_PENDING_OTP) instanceof PendingOtp p ? p : null;
        if (pending == null || pending.expiresAt().isBefore(Instant.now()) || pending.attempts() >= OTP_MAX_ATTEMPTS) {
            if (session != null) {
                session.removeAttribute(SESSION_PENDING_OTP);
            }
            throw new ApiException(HttpStatus.UNAUTHORIZED, "PHIEN_HET_HAN",
                    "Phiên xác thực đã hết hạn, vui lòng đăng nhập lại");
        }
        try {
            authService.verifyOtp(pending.userId(), body.code());
        } catch (ApiException ex) {
            session.setAttribute(SESSION_PENDING_OTP, pending.withAttempt());
            throw ex;
        }
        session.removeAttribute(SESSION_PENDING_OTP);
        completeLogin(pending.userId(), pending.username(), request, response);
        return new LoginResponse(false);
    }

    private void completeLogin(UUID userId, String username, HttpServletRequest request, HttpServletResponse response) {
        // Hủy phiên cũ, tạo phiên mới khi đăng nhập thành công: chống chiếm phiên (session fixation)
        // và không mang theo dữ liệu phiên của người đăng nhập trước trên cùng trình duyệt.
        HttpSession old = request.getSession(false);
        if (old != null) {
            old.invalidate();
        }
        request.getSession(true);

        AppPrincipal principal = new AppPrincipal(userId, username);
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                principal, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, request, response);

        UUID autoCompany = authService.afterLogin(userId, username);
        if (autoCompany != null) {
            request.getSession().setAttribute(TenantFilter.SESSION_COMPANY, autoCompany);
        }
    }

    private void limit(String key) {
        if (!rateLimiter.tryAcquire(key)) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "QUA_NHIEU_LAN_THU",
                    "Bạn thử quá nhiều lần, vui lòng đợi 1 phút rồi thử lại");
        }
    }
}
