package ch14;

import static kit.Kit.*;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.SecureRandom;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 30초마다 바뀌는 여섯 자리(TOTP, RFC 6238). 서버와 앱이 같은 비밀값과 같은 시계를 가져요. */
public class Totp {
    // #region code
    /** 지금이 몇 번째 30초인지를 HMAC에 넣고, 여섯 자리로 줄여요. */
    static String code(byte[] secret, long step, int digits) throws Exception {
        var mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(secret, "HmacSHA1"));
        byte[] h = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
        int at = h[h.length - 1] & 0xf;                       // RFC 4226의 자르는 법
        int n = ByteBuffer.wrap(h, at, 4).getInt() & 0x7fffffff;
        return String.format("%0" + digits + "d", n % (int) Math.pow(10, digits));
    }
    // #endregion

    // #region verify
    /** 등록한 기기 하나. 마지막으로 받아들인 30초를 기억해요. */
    static final class Device {
        final byte[] secret; long lastUsed = -1;
        Device(byte[] secret) { this.secret = secret; }

        /** 시계가 조금 어긋나도 되게 앞 칸까지 봐 주고, 쓴 칸은 다시 안 받아요. */
        synchronized boolean accept(String typed, long seconds) throws Exception {
            for (long step = seconds / 30; step >= seconds / 30 - 1; step--) {
                boolean same = MessageDigest.isEqual(
                        code(secret, step, 6).getBytes(), typed.getBytes());
                if (same && step > lastUsed) { lastUsed = step; return true; }
            }
            return false;
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        // RFC 6238 부록 B의 시험 값(SHA1, 여덟 자리). 비밀값도 RFC에 공개된 것이에요
        byte[] rfc = "12345678901234567890".getBytes(); long[] at = {59, 1111111109, 1111111111, 1234567890, 2000000000, 20000000000L};
        String[] want = {"94287082", "07081804", "14050471", "89005924", "69279037", "65353130"}; int ok = 0;
        for (int i = 0; i < at.length; i++) if (code(rfc, at[i] / 30, 8).equals(want[i])) ok++;
        say("RFC 6238의 시험 값 %d개 가운데 %d개가 맞아요", at.length, ok); say("");

        byte[] secret = new byte[20]; new SecureRandom().nextBytes(secret); long now = 1_800_000_000L; int[] w = {46, 10};
        row(w, "입력한 때", "결과"); var phone = new Device(secret); String c = code(secret, now / 30, 6);
        row(w, "만들자마자", yes(phone.accept(c, now)));
        row(w, "같은 코드를 5초 뒤에 한 번 더", yes(phone.accept(c, now + 5)));
        var second = new Device(secret); row(w, "만들고 40초 뒤(앞 칸까지 봐 줌)", yes(second.accept(c, now + 40)));
        var third = new Device(secret); row(w, "만들고 70초 뒤", yes(third.accept(c, now + 70)));
        var fourth = new Device(secret); row(w, "가짜 사이트에 적은 것을 공격자가 바로 옮김", yes(fourth.accept(c, now + 8)));
    }
    static String yes(boolean b) { return b ? "받음" : "거절"; }
}
