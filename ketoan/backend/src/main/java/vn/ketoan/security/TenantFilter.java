package vn.ketoan.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;

import vn.ketoan.common.ErrorResponse;
import vn.ketoan.company.Company;
import vn.ketoan.company.CompanyRepository;
import vn.ketoan.company.Membership;
import vn.ketoan.company.MembershipRepository;
import vn.ketoan.tenant.TenantContext;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/**
 * Chạy sau bước xác thực của Spring Security, ở MỖI request:
 * <ul>
 *   <li>Đọc lại người dùng từ CSDL: bị khóa / vô hiệu hóa thì hủy phiên ngay.</li>
 *   <li>Xác định công ty đang chọn và vai trò (thu hồi quyền có hiệu lực ngay).</li>
 *   <li>Đặt {@link TenantContext} để kết nối CSDL được gán đúng công ty (RLS).</li>
 *   <li>Người dùng phải đổi mật khẩu thì chỉ được gọi các chức năng đổi mật khẩu / đăng xuất.</li>
 * </ul>
 * Không đăng ký thành @Component để tránh Spring Boot tự gắn thêm một lần ngoài chuỗi bảo mật.
 */
public class TenantFilter extends OncePerRequestFilter {

    public static final String SESSION_COMPANY = "KETOAN_COMPANY_ID";

    private final AppUserRepository users;
    private final MembershipRepository memberships;
    private final CompanyRepository companies;
    private final ObjectMapper objectMapper;

    public TenantFilter(AppUserRepository users, MembershipRepository memberships, CompanyRepository companies,
                        ObjectMapper objectMapper) {
        this.users = users;
        this.memberships = memberships;
        this.companies = companies;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof AppPrincipal principal) {
                Optional<AppUser> found = users.findById(principal.id());
                if (found.isEmpty() || !found.get().isActive() || found.get().isLocked(Instant.now())) {
                    HttpSession session = request.getSession(false);
                    if (session != null) {
                        session.invalidate();
                    }
                    SecurityContextHolder.clearContext();
                    writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "PHIEN_KHONG_HOP_LE",
                            "Phiên đăng nhập không còn hiệu lực, vui lòng đăng nhập lại");
                    return;
                }
                AppUser user = found.get();

                UUID companyId = null;
                Role role = null;
                HttpSession session = request.getSession(false);
                Object selected = session == null ? null : session.getAttribute(SESSION_COMPANY);
                if (selected instanceof UUID candidate) {
                    Optional<Membership> membership = memberships.findByUserIdAndCompanyId(user.getId(), candidate);
                    Optional<Company> company = companies.findById(candidate);
                    if (membership.isPresent() && company.isPresent() && company.get().isActive()) {
                        companyId = candidate;
                        role = membership.get().getRole();
                    } else {
                        session.removeAttribute(SESSION_COMPANY);
                    }
                }

                TenantContext.set(new TenantContext.State(user.getId(), user.getUsername(), user.isSystemAdmin(),
                        companyId, role));

                if (user.isMustChangePassword() && !allowedWhileMustChangePassword(request)) {
                    writeError(response, HttpServletResponse.SC_FORBIDDEN, "PHAI_DOI_MAT_KHAU",
                            "Bạn cần đổi mật khẩu trước khi tiếp tục");
                    return;
                }
            }
            chain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private static boolean allowedWhileMustChangePassword(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return path.startsWith("/api/auth/") || path.equals("/api/profile/password");
    }

    private void writeError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(code, message));
    }
}
