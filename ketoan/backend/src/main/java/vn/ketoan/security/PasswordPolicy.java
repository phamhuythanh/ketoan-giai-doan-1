package vn.ketoan.security;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Quy tắc mật khẩu và sinh mật khẩu tạm. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 128;

    private static final Set<String> COMMON = Set.of(
            "password", "matkhau", "123456789", "1234567890", "qwerty", "admin", "ketoan", "abc123", "iloveyou");

    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGIT = "23456789";
    private static final String SYMBOL = "@#$%&*!?";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordPolicy() {
    }

    /** Danh sách lỗi (rỗng nếu mật khẩu đạt). */
    public static List<String> violations(String password, String username) {
        List<String> errors = new ArrayList<>();
        if (password == null || password.length() < MIN_LENGTH) {
            errors.add("Mật khẩu phải có ít nhất " + MIN_LENGTH + " ký tự");
            return errors;
        }
        if (password.length() > MAX_LENGTH) {
            errors.add("Mật khẩu quá dài");
        }
        if (password.chars().noneMatch(Character::isUpperCase)) {
            errors.add("Mật khẩu phải có chữ in hoa");
        }
        if (password.chars().noneMatch(Character::isLowerCase)) {
            errors.add("Mật khẩu phải có chữ thường");
        }
        if (password.chars().noneMatch(Character::isDigit)) {
            errors.add("Mật khẩu phải có chữ số");
        }
        String lower = password.toLowerCase(Locale.ROOT);
        if (username != null && username.length() >= 3 && lower.contains(username.toLowerCase(Locale.ROOT))) {
            errors.add("Mật khẩu không được chứa tên đăng nhập");
        }
        for (String common : COMMON) {
            if (lower.contains(common)) {
                errors.add("Mật khẩu quá dễ đoán");
                break;
            }
        }
        return errors;
    }

    /** Sinh mật khẩu tạm 16 ký tự, luôn đạt quy tắc. */
    public static String generateTemporary() {
        String all = UPPER + LOWER + DIGIT + SYMBOL;
        char[] chars = new char[16];
        chars[0] = pick(UPPER);
        chars[1] = pick(LOWER);
        chars[2] = pick(DIGIT);
        chars[3] = pick(SYMBOL);
        for (int i = 4; i < chars.length; i++) {
            chars[i] = pick(all);
        }
        for (int i = chars.length - 1; i > 0; i--) {
            int j = RANDOM.nextInt(i + 1);
            char t = chars[i];
            chars[i] = chars[j];
            chars[j] = t;
        }
        return new String(chars);
    }

    private static char pick(String source) {
        return source.charAt(RANDOM.nextInt(source.length()));
    }
}
