package ch58;

import static kit.Kit.*;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** 데이터를 잠그는 키, 그 키를 싸는 키, 서명하는 키, 부르는 쪽의 키. 넷은 쓰는 곳도 버리는 때도 달라요. */
public class KeyCare {
    static final SecureRandom RANDOM = new SecureRandom();
    static SecretKey aes() { byte[] b = new byte[32]; RANDOM.nextBytes(b); return new SecretKeySpec(b, "AES"); }
    static byte[] utf8(String s) { return s.getBytes(StandardCharsets.UTF_8); }

    // #region lock
    record Box(byte[] iv, byte[] data) {}

    /** AES-GCM. label은 숨기지는 않지만, 바뀌면 풀리지 않아요. */
    static Box lock(SecretKey key, byte[] plain, String label)
            throws GeneralSecurityException {
        byte[] iv = new byte[12];                       // 잠글 때마다 새로
        RANDOM.nextBytes(iv);
        var c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(128, iv));
        c.updateAAD(utf8(label));
        return new Box(iv, c.doFinal(plain));
    }
    static byte[] open(SecretKey key, Box box, String label)
            throws GeneralSecurityException {
        var c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, box.iv));
        c.updateAAD(utf8(label));
        return c.doFinal(box.data);
    }
    // #endregion

    // #region vault
    /** 키를 싸는 키(KEK)는 여기서 나가지 않아요. 싸고 푸는 일만 해 줘요. */
    static class Vault {
        private final Map<String, SecretKey> keks = new HashMap<>();
        String now;
        void rotate() {
            now = "k" + (keks.size() + 1);
            keks.put(now, aes());
        }
        void destroy(String id) { keks.remove(id); }

        Box wrap(SecretKey dek) throws GeneralSecurityException {
            return lock(keks.get(now), dek.getEncoded(), now);
        }
        SecretKey unwrap(String id, Box wrapped) throws GeneralSecurityException {
            var kek = keks.get(id);
            if (kek == null) throw new KeyException("버린 키: " + id);
            return new SecretKeySpec(open(kek, wrapped, id), "AES");
        }
    }
    // #endregion
    // #region envelope
    /** 한 줄에 셋을 둬요: 어느 KEK로 쌌는지, 싼 DEK, 잠근 값. */
    record Sealed(String kek, Box dek, Box value) {}

    static Sealed seal(Vault vault, String plain, String where)
            throws GeneralSecurityException {
        SecretKey dek = aes();                          // 이 줄만의 키
        return new Sealed(vault.now, vault.wrap(dek),
                lock(dek, utf8(plain), where));
    }
    static String unseal(Vault vault, Sealed s, String where)
            throws GeneralSecurityException {
        SecretKey dek = vault.unwrap(s.kek, s.dek);
        return new String(open(dek, s.value, where), StandardCharsets.UTF_8);
    }
    /** 싸는 키를 바꿀 때: DEK만 다시 싸요. 잠근 값은 안 건드려요. */
    static Sealed rewrap(Vault vault, Sealed s) throws GeneralSecurityException {
        return new Sealed(vault.now, vault.wrap(vault.unwrap(s.kek, s.dek)),
                s.value);
    }
    // #endregion

    static String tail(String phone) { return "…" + phone.substring(phone.length() - 4); }
    static String see(Vault v, Sealed s, String where) { try { return tail(unseal(v, s, where)); } catch (AEADBadTagException e) { return "안 풀림"; } catch (GeneralSecurityException e) { return "못 읽음"; } }

    // #region partner
    /** 원래 키는 만들 때 한 번만 보여 줘요. 저장하는 것은 해시예요. */
    static class Partners {
        record Key(String owner, byte[] hash, long[] lastUsed) {}
        final Map<String, Key> keys = new LinkedHashMap<>();

        String issue(String owner) throws GeneralSecurityException {
            byte[] raw = new byte[32];
            RANDOM.nextBytes(raw);                      // 짐작할 수 없는 256비트
            String id = "key" + (keys.size() + 1);
            String secret = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(raw);
            keys.put(id, new Key(owner, sha(secret), new long[1]));
            return id + "." + secret;
        }
        int call(String sent, long now) throws GeneralSecurityException {
            String[] p = sent.split("\\.", 2);
            Key k = keys.get(p[0]);
            if (k == null || !MessageDigest.isEqual(k.hash, sha(p[1])))
                return 401;
            k.lastUsed[0] = now;                        // 버려도 되는지 볼 기록
            return 200;
        }
    }
    // #endregion
    static byte[] sha(String s) throws GeneralSecurityException { return MessageDigest.getInstance("SHA-256").digest(utf8(s)); }

    static byte[] mac(SecretKey key, String body) throws GeneralSecurityException { var m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key.getEncoded(), "HmacSHA256")); return m.doFinal(utf8(body)); }

    public static void main(String[] args) throws Exception {
        String p1 = "01000001111", p2 = "01000002222";      // 지어낸 번호
        var vault = new Vault(); vault.rotate();

        int[] a = {34, 18, 18}; row(a, "저장된 줄을 바꿔치기", "이름표 없음", "이름표 있음");
        var no1 = seal(vault, p1, ""); var no2 = seal(vault, p2, ""); var yes1 = seal(vault, p1, "member/u1/phone"); var yes2 = seal(vault, p2, "member/u2/phone");
        row(a, "u1의 칸에서 u1 번호 읽기", see(vault, no1, ""), see(vault, yes1, "member/u1/phone"));
        row(a, "u2의 값을 u1의 칸에 베껴 넣음", see(vault, no2, ""), see(vault, yes2, "member/u1/phone"));
        yes1.value.data[0] ^= 1; no1.value.data[0] ^= 1; row(a, "잠근 값의 한 비트를 바꿈", see(vault, no1, ""), see(vault, yes1, "member/u1/phone"));

        int lines = 2_000; String big = "가".repeat(1_000); var table = new ArrayList<Sealed>(); for (int i = 0; i < lines; i++) table.add(seal(vault, big, "doc/" + i));
        var backup = List.copyOf(table); vault.rotate(); long wrapped = 0, whole = 0; int half = lines / 2;
        for (int i = 0; i < half; i++) { var s = rewrap(vault, table.get(i)); wrapped += s.dek.data.length; whole += s.value.data.length; table.set(i, s); }
        say(""); say("3,000바이트짜리 %,d줄 가운데 앞 절반의 싸는 키를 k1에서 k2로 바꿈", lines); say("  다시 잠근 크기: 싼 키만 %,d바이트 (값까지 했다면 %,d바이트)", wrapped, whole);
        int[] b = {26, 12, 12, 12}; row(b, "", "앞 절반", "뒤 절반", "어제 백업"); row(b, "k1과 k2가 다 있음", count(vault, table, 0, half), count(vault, table, half, lines), count(vault, backup, 0, lines));
        vault.destroy("k1"); row(b, "여기서 k1을 버림", count(vault, table, 0, half), count(vault, table, half, lines), count(vault, backup, 0, lines));

        // #region oneKey
        // 토큰 서명 키가 새어 나갔어요. 그 키를 바로 버려요.
        SecretKey one = aes();                          // 하나로 둘 다
        SecretKey sign = aes(), data = aes();           // 일마다 하나씩
        // #endregion
        String token = "u1/rental.read"; byte[] byOne = mac(one, token), bySign = mac(sign, token); var phoneOne = lock(one, utf8(p1), "u1"); var phoneData = lock(data, utf8(p1), "u1");
        SecretKey fresh = aes();                        // 버린 자리에 새 키
        say(""); int[] c = {30, 18, 18}; row(c, "새어 나간 서명 키를 버린 뒤", "키 하나로 둘 다", "일마다 다른 키");
        row(c, "훔친 키로 만든 토큰", MessageDigest.isEqual(byOne, mac(fresh, token)) ? 200 : 401, MessageDigest.isEqual(bySign, mac(fresh, token)) ? 200 : 401);
        row(c, "저장해 둔 전화번호", plain(fresh, phoneOne), plain(data, phoneData)); row(c, "도둑이 백업 파일도 가졌다면", plain(one, phoneOne) + " 읽음", plain(sign, phoneData));

        var partners = new Partners(); String old = partners.issue("보험사");
        say(""); int[] d = {30, 14, 14, 20}; row(d, "보험사 서버 두 대가 부름", "서버 1", "서버 2", "옛 키를 쓴 마지막 날");
        row(d, "1일: 옛 키 하나", partners.call(old, 1), partners.call(old, 1), partners.keys.get("key1").lastUsed[0] + "일"); String next = partners.issue("보험사");
        row(d, "2일: 새 키도 발급, 서버 1만", partners.call(next, 2), partners.call(old, 2), partners.keys.get("key1").lastUsed[0] + "일");
        row(d, "3일: 서버 2도 바꿈", partners.call(next, 3), partners.call(next, 3), partners.keys.get("key1").lastUsed[0] + "일"); partners.keys.remove("key1");
        row(d, "9일: 옛 키를 버림", partners.call(next, 9), partners.call(next, 9), "버림");
        var hasty = new Partners(); String o = hasty.issue("보험사"); String n = hasty.issue("보험사"); hasty.keys.remove("key1"); row(d, "반례: 2일에 옛 키부터 버림", hasty.call(n, 2), hasty.call(o, 2), "모름");
        say("9일 뒤에 옛 키로 부르면 %d", partners.call(old, 9));
    }
    static String count(Vault v, List<Sealed> t, int from, int to) { int ok = 0; for (int i = from; i < to; i++) try { unseal(v, t.get(i), "doc/" + i); ok++; } catch (GeneralSecurityException e) { } return ok == to - from ? "모두 읽힘" : ok == 0 ? "못 읽음" : ok + "줄"; }
    static String plain(SecretKey k, Box b) { try { return tail(new String(open(k, b, "u1"), StandardCharsets.UTF_8)); } catch (GeneralSecurityException e) { return "못 읽음"; } }
}
