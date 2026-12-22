package vn.ketoan.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class TotpServiceTest {

    // Khóa mẫu của RFC 6238 (SHA1): "12345678901234567890"
    private static final byte[] RFC_KEY = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void khopVecTorChuanRfc6238() {
        TotpService totp = new TotpService();
        // RFC 6238: T=59s -> 94287082 (8 số) -> 6 số cuối 287082
        assertEquals("287082", totp.generate(RFC_KEY, 59 / 30));
        // T=1111111109 -> 07081804 -> 081804
        assertEquals("081804", totp.generate(RFC_KEY, 1111111109L / 30));
    }

    @Test
    void chapNhanMaDungVaChongDungLai() {
        Clock clock = Clock.fixed(Instant.ofEpochSecond(1111111109L), ZoneOffset.UTC);
        TotpService totp = new TotpService(clock);
        String secret = Base32.encode(RFC_KEY);
        long step = totp.verify(secret, "081804", 0);
        assertEquals(1111111109L / 30, step);
        // Dùng lại đúng mã đó -> bị từ chối
        assertEquals(-1, totp.verify(secret, "081804", step));
        // Mã sai / sai định dạng
        assertEquals(-1, totp.verify(secret, "000000", 0));
        assertEquals(-1, totp.verify(secret, "12ab56", 0));
    }

    @Test
    void base32MaHoaGiaiMaKhuHoi() {
        byte[] data = new byte[20];
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) (i * 13 + 7);
        }
        assertTrue(java.util.Arrays.equals(data, Base32.decode(Base32.encode(data))));
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", Base32.encode(RFC_KEY));
    }
}
