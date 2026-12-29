package ch45;

import static lab.Lab.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 장치 서명의 비밀을 바꾸는 동안, 자물쇠 100대가 하나씩 새 비밀로 넘어가요. */
public class Rotate {
    // #region verify
    record Keys(Map<String, byte[]> accepted) {                            // 이름 → 비밀. 바꾸는 동안에는 둘이에요
        boolean ok(String name, byte[] body, byte[] sign) throws Exception {
            byte[] key = accepted.get(name);
            return key != null && java.security.MessageDigest.isEqual(hmac(key, body), sign);
        }
    }
    // #endregion
    static byte[] hmac(byte[] key, byte[] body) throws Exception { var m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256")); return m.doFinal(body); }
    static byte[] b(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    public static void main(String[] a) throws Exception {
        byte[] old = b("lab-old-secret"), fresh = b("lab-new-secret");
        var both = new Keys(Map.of("k1", old, "k2", fresh)); var onlyNew = new Keys(Map.of("k2", fresh)); var onlyOld = new Keys(Map.of("k1", old));
        say("새 비밀을 받은 자물쇠   한 번에 바꿈   둘 다 받음");
        for (int moved : new int[] {0, 30, 70, 100}) {
            int cut = 0, overlap = 0;
            for (int lock = 0; lock < 100; lock++) {
                boolean n = lock < moved; byte[] body = b("{\"command_id\":\"C" + lock + "\"}"), sign = hmac(n ? fresh : old, body); String name = n ? "k2" : "k1";
                if ((moved == 0 ? onlyOld : onlyNew).ok(name, body, sign)) cut++;
                if (both.ok(name, body, sign)) overlap++;
            }
            say("  %3d대               확인 %3d대     확인 %3d대", moved, cut, overlap);
        }
        byte[] body = b("{}"); say("옛 비밀을 표에서 지운 뒤, 옛 비밀로 만든 서명: %s", onlyNew.ok("k1", body, hmac(old, body)) ? "통과" : "거절");
    }
}
