package vn.ketoan.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class PasswordAndCryptoTest {

    @Test
    void quyTacMatKhau() {
        assertFalse(PasswordPolicy.violations("ngan", "an").isEmpty());
        assertFalse(PasswordPolicy.violations("khongcochuhoa1", "an").isEmpty());
        assertFalse(PasswordPolicy.violations("KHONGCOCHUTHUONG1", "an").isEmpty());
        assertFalse(PasswordPolicy.violations("KhongCoChuSo", "an").isEmpty());
        assertFalse(PasswordPolicy.violations("Nguyenvana2026", "nguyenvana").isEmpty());
        assertFalse(PasswordPolicy.violations("Password2026x", "an").isEmpty());
        assertTrue(PasswordPolicy.violations("Ke-T0an-Vung-Tau", "an").isEmpty());
    }

    @Test
    void matKhauTamLuonDatQuyTac() {
        for (int i = 0; i < 500; i++) {
            String p = PasswordPolicy.generateTemporary();
            assertEquals(16, p.length());
            assertTrue(PasswordPolicy.violations(p, "nguoidung").isEmpty(), p);
        }
    }

    @Test
    void maHoaAesGcm() {
        String key = Base64.getEncoder().encodeToString(new byte[32]);
        CryptoService crypto = new CryptoService(key);
        String a = crypto.encrypt("BI-MAT");
        String b = crypto.encrypt("BI-MAT");
        assertNotEquals(a, b, "Mỗi lần mã hóa phải ra kết quả khác (IV ngẫu nhiên)");
        assertEquals("BI-MAT", crypto.decrypt(a));
        // Sửa 1 ký tự dữ liệu mã hóa -> giải mã phải thất bại (chống giả mạo)
        char[] chars = a.toCharArray();
        chars[20] = chars[20] == 'A' ? 'B' : 'A';
        assertThrows(IllegalStateException.class, () -> crypto.decrypt(new String(chars)));
    }

    @Test
    void thieuKhoaMaHoaThiKhongKhoiDong() {
        assertThrows(IllegalStateException.class, () -> new CryptoService(""));
        assertThrows(IllegalStateException.class,
                () -> new CryptoService(Base64.getEncoder().encodeToString(new byte[16])));
    }
}
