package vn.ketoan.security;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;

import com.fasterxml.jackson.databind.ObjectMapper;

import vn.ketoan.audit.AuditService;
import vn.ketoan.common.ErrorResponse;
import vn.ketoan.company.CompanyRepository;
import vn.ketoan.company.MembershipRepository;
import vn.ketoan.user.AppUserRepository;

/**
 * Cấu hình bảo mật:
 * - Phiên đăng nhập phía máy chủ (cookie HttpOnly, Secure, SameSite=Strict), không lưu token trong trình duyệt.
 * - Chống CSRF bằng cookie XSRF-TOKEN + header X-XSRF-TOKEN cho mọi request thay đổi dữ liệu.
 * - Mọi API (trừ lấy CSRF / đăng nhập) đều yêu cầu đăng nhập; quyền chi tiết kiểm tra trong từng chức năng.
 * - Header bảo mật: CSP, chống nhúng iframe, HSTS, không gửi Referrer.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SecurityContextRepository contextRepository,
                                                   AppUserRepository users,
                                                   MembershipRepository memberships,
                                                   CompanyRepository companies,
                                                   AuditService audit,
                                                   ObjectMapper objectMapper,
                                                   @Value("${server.servlet.session.cookie.secure:true}") boolean secureCookie)
            throws Exception {

        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookieCustomizer(cookie -> cookie.sameSite("Strict").secure(secureCookie).path("/"));

        AuthenticationEntryPoint unauthorized = (request, response, ex) -> writeJson(objectMapper, response,
                HttpServletResponse.SC_UNAUTHORIZED, "CHUA_DANG_NHAP", "Bạn chưa đăng nhập hoặc phiên đã hết hạn");
        AccessDeniedHandler denied = (request, response, ex) -> writeJson(objectMapper, response,
                HttpServletResponse.SC_FORBIDDEN, "TU_CHOI", "Yêu cầu bị từ chối (thiếu quyền hoặc mã CSRF không hợp lệ)");

        http
                .securityContext(sc -> sc.securityContextRepository(contextRepository))
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
                .sessionManagement(sm -> sm
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(f -> f.changeSessionId()))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/auth/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/otp").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(denied))
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(logout -> logout
                        .logoutUrl("/api/auth/logout")
                        .addLogoutHandler((request, response, authentication) -> {
                            if (authentication != null && authentication.getPrincipal() instanceof AppPrincipal p) {
                                audit.logSystem("DANG_XUAT", p.id(), p.username(), null, null, Map.of());
                            }
                        })
                        .logoutSuccessHandler((request, response, authentication) ->
                                response.setStatus(HttpServletResponse.SC_NO_CONTENT))
                        .invalidateHttpSession(true)
                        .deleteCookies("KETOAN_SESSION"))
                .headers(headers -> headers
                        .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'"))
                        .frameOptions(frame -> frame.deny())
                        .referrerPolicy(ref -> ref.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER))
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31_536_000)))
                .addFilterAfter(new TenantFilter(users, memberships, companies, objectMapper), AuthorizationFilter.class);

        return http.build();
    }

    private static void writeJson(ObjectMapper objectMapper, HttpServletResponse response, int status, String code,
                                  String message) throws java.io.IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(code, message));
    }
}
