package vn.ketoan.security;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Giới hạn số lần thử đăng nhập / nhập OTP theo IP trong 1 phút (chống dò mật khẩu).
 * Lưu trong bộ nhớ: phù hợp khi chạy 1 máy chủ. Nếu chạy nhiều máy chủ cần chuyển sang bộ đếm dùng chung.
 */
@Component
public class LoginRateLimiter {

    private static final long WINDOW_MS = 60_000;
    private static final int MAX_KEYS = 10_000;

    private final int maxPerWindow;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public LoginRateLimiter(@Value("${app.security.login-rate-per-minute:10}") int maxPerWindow) {
        this.maxPerWindow = maxPerWindow;
    }

    public boolean tryAcquire(String key) {
        long now = System.currentTimeMillis();
        if (hits.size() > MAX_KEYS) {
            cleanup(now);
        }
        Deque<Long> times = hits.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && now - times.peekFirst() > WINDOW_MS) {
                times.pollFirst();
            }
            if (times.size() >= maxPerWindow) {
                return false;
            }
            times.addLast(now);
            return true;
        }
    }

    private void cleanup(long now) {
        hits.entrySet().removeIf(e -> {
            Deque<Long> times = e.getValue();
            synchronized (times) {
                return times.isEmpty() || now - times.peekLast() > WINDOW_MS;
            }
        });
    }
}
