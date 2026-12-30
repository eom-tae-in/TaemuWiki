import java.nio.ByteBuffer;
import java.time.Instant;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 인증 앱의 여섯 자리 숫자를 만들고 확인해요 (RFC 6238). 비밀은 처음에 QR 코드로 나눠 가진 값이에요. */
class Otp {
    static String code(byte[] secret, long step, int digits) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA1"); mac.init(new SecretKeySpec(secret, "HmacSHA1"));
        byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
        int at = h[19] & 0xf, n = ByteBuffer.wrap(h, at, 4).getInt() & 0x7fffffff;   // 스무 바이트 가운데 네 바이트를 골라요
        return ("%0" + digits + "d").formatted(n % (int) Math.pow(10, digits));
    }

    static long last = -1;                                    // 마지막으로 받아 준 30초 칸

    /** 지금 칸과 바로 앞 칸만 받고, 한 번 쓴 칸은 다시 안 받아요. */
    static boolean check(byte[] secret, String typed, long now) throws Exception {
        for (long step = now / 30; step >= now / 30 - 1; step--)
            if (step > last && code(secret, step, 6).equals(typed)) { last = step; return true; }
        return false;
    }

    public static void main(String[] a) throws Exception {
        byte[] secret = "12345678901234567890".getBytes();    // RFC 6238의 시험용 비밀
        System.out.println("RFC의 시험 값   59초 " + code(secret, 59 / 30, 8) + ", 1111111109초 " + code(secret, 1111111109L / 30, 8));
        long now = a.length > 0 ? Long.parseLong(a[0]) : Instant.now().getEpochSecond(); String typed = code(secret, now / 30, 6);
        System.out.println("지금 숫자       " + typed + ", 30초 뒤 " + code(secret, now / 30 + 1, 6));
        System.out.println("처음 넣음       " + check(secret, typed, now));
        System.out.println("또 넣음         " + check(secret, typed, now + 1));
        String next = code(secret, now / 30 + 3, 6);
        System.out.println("한 칸 늦게 넣음 " + check(secret, next, now + 120));
        System.out.println("두 칸 늦게 넣음 " + check(secret, code(secret, now / 30 + 5, 6), now + 210));
    }
}
