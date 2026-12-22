package vn.ketoan.admin;

import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import vn.ketoan.security.PasswordPolicy;
import vn.ketoan.user.AppUser;
import vn.ketoan.user.AppUserRepository;

/**
 * Tạo tài khoản quản trị hệ thống đầu tiên khi CSDL chưa có người dùng nào.
 * Mật khẩu lấy từ biến môi trường APP_ADMIN_PASSWORD, phải đạt quy tắc mật khẩu;
 * người dùng bắt buộc đổi mật khẩu ở lần đăng nhập đầu.
 */
@Component
public class AdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrap.class);

    private final AppUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String username;
    private final String password;

    public AdminBootstrap(AppUserRepository users, PasswordEncoder passwordEncoder,
                          @Value("${app.bootstrap.admin-username:admin}") String username,
                          @Value("${app.bootstrap.admin-password:}") String password) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.username = username == null ? "admin" : username.trim().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.count() > 0) {
            return;
        }
        if (password == null || password.isBlank()) {
            throw new IllegalStateException(
                    "CSDL chưa có người dùng: cần đặt APP_ADMIN_PASSWORD để tạo tài khoản quản trị đầu tiên");
        }
        List<String> errors = PasswordPolicy.violations(password, username);
        if (!errors.isEmpty()) {
            throw new IllegalStateException("APP_ADMIN_PASSWORD chưa đạt quy tắc mật khẩu: " + String.join("; ", errors));
        }
        users.save(new AppUser(username, "Quản trị hệ thống", null, passwordEncoder.encode(password), true));
        log.warn("Đã tạo tài khoản quản trị hệ thống '{}'. Hãy đăng nhập, đổi mật khẩu và xóa APP_ADMIN_PASSWORD khỏi cấu hình.",
                username);
    }
}
