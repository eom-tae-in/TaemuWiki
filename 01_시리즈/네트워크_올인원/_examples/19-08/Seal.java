import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.*;
import javax.crypto.*;
import javax.crypto.spec.*;

/** 웹 푸시의 내용을 기기만 풀 수 있게 잠가요(RFC 8291). JDK만 써요.  java Seal.java */
public class Seal {
    static final Base64.Decoder IN = Base64.getUrlDecoder(); static final Base64.Encoder OUT = Base64.getUrlEncoder().withoutPadding();

    /** 기기의 공개 열쇠와 auth 값으로 글을 잠가요. 푸시 서비스는 열쇠가 없어서 못 읽어요 */
    static byte[] seal(byte[] text, byte[] device, byte[] auth, KeyPair once, byte[] salt) throws Exception {
        byte[] mine = point((ECPublicKey) once.getPublic());
        byte[][] keys = keys(shared(once.getPrivate(), device), auth, device, mine, salt);
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(keys[0], "AES"), new GCMParameterSpec(128, keys[1]));
        byte[] body = aes.doFinal(join(text, new byte[] { 2 }));                             // 2는 "여기가 끝"이라는 표시
        return ByteBuffer.allocate(86 + body.length).put(salt).putInt(4096).put((byte) 65).put(mine).put(body).array();
    }
    /** 기기가 하는 일. 진짜로는 브라우저가 해요 */
    static byte[] open(byte[] box, KeyPair device, byte[] auth) throws Exception {
        byte[] salt = Arrays.copyOf(box, 16), theirs = Arrays.copyOfRange(box, 21, 86), mine = point((ECPublicKey) device.getPublic());
        byte[][] keys = keys(shared(device.getPrivate(), theirs), auth, mine, theirs, salt);
        Cipher aes = Cipher.getInstance("AES/GCM/NoPadding");
        aes.init(Cipher.DECRYPT_MODE, new SecretKeySpec(keys[0], "AES"), new GCMParameterSpec(128, keys[1]));
        byte[] text = aes.doFinal(box, 86, box.length - 86); return Arrays.copyOf(text, text.length - 1);
    }
    static byte[][] keys(byte[] shared, byte[] auth, byte[] device, byte[] server, byte[] salt) throws Exception {
        byte[] first = mac(mac(auth, shared), join("WebPush: info\0".getBytes(), device, server, new byte[] { 1 }));
        byte[] base = mac(salt, first);
        return new byte[][] { Arrays.copyOf(mac(base, "Content-Encoding: aes128gcm\0\1".getBytes()), 16), Arrays.copyOf(mac(base, "Content-Encoding: nonce\0\1".getBytes()), 12) };
    }
    static byte[] mac(byte[] key, byte[] data) throws Exception { Mac m = Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(key, "HmacSHA256")); return m.doFinal(data); }
    static byte[] join(byte[]... parts) { int n = 0; for (var p : parts) n += p.length; var b = ByteBuffer.allocate(n); for (var p : parts) b.put(p); return b.array(); }
    static byte[] shared(PrivateKey mine, byte[] theirs) throws Exception { KeyAgreement k = KeyAgreement.getInstance("ECDH"); k.init(mine); k.doPhase(publicKey(theirs), true); return k.generateSecret(); }
    static ECParameterSpec curve() throws Exception { var p = AlgorithmParameters.getInstance("EC"); p.init(new ECGenParameterSpec("secp256r1")); return p.getParameterSpec(ECParameterSpec.class); }
    static PublicKey publicKey(byte[] p) throws Exception {
        return KeyFactory.getInstance("EC").generatePublic(new ECPublicKeySpec(new ECPoint(new BigInteger(1, Arrays.copyOfRange(p, 1, 33)), new BigInteger(1, Arrays.copyOfRange(p, 33, 65))), curve())); }
    static byte[] point(ECPublicKey k) { return join(new byte[] { 4 }, fixed(k.getW().getAffineX()), fixed(k.getW().getAffineY())); }
    static byte[] fixed(BigInteger n) { byte[] b = n.toByteArray(), out = new byte[32]; for (int i = 0; i < Math.min(32, b.length); i++) out[31 - i] = b[b.length - 1 - i]; return out; }
    static KeyPair fresh() throws Exception { var g = KeyPairGenerator.getInstance("EC"); g.initialize(new ECGenParameterSpec("secp256r1")); return g.generateKeyPair(); }
    static KeyPair given(String secret, String open) throws Exception {
        return new KeyPair(publicKey(IN.decode(open)), KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(new BigInteger(1, IN.decode(secret)), curve()))); }

    public static void main(String[] a) throws Exception {
        // RFC 8291 5절의 보기로 맞는지 확인해요
        KeyPair device = given("q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94", "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4");
        KeyPair once = given("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw", "BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8");
        byte[] auth = IN.decode("BTBZMqHH6r4Tts7J_aSIgg");
        String want = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN";
        String got = OUT.encodeToString(seal("When I grow up, I want to be a watermelon".getBytes(), IN.decode("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4"), auth, once, IN.decode("DGv6ra1nlYgDCS1FRnbzlw")));
        System.out.println("RFC 8291의 보기와 " + (got.equals(want) ? "같음" : "다름") + ", 풀면: " + new String(open(IN.decode(want), device, auth)));

        KeyPair phone = fresh(); byte[] salt = new byte[16], secret = new byte[16]; new SecureRandom().nextBytes(salt); new SecureRandom().nextBytes(secret);
        byte[] text = "{\"title\":\"배송 출발\"}".getBytes(), box = seal(text, point((ECPublicKey) phone.getPublic()), secret, fresh(), salt);
        System.out.println("원래 " + text.length + "바이트, 푸시 서비스가 보는 것 " + box.length + "바이트: " + HexFormat.of().formatHex(box, 86, 102) + "…");
        System.out.println("기기가 푼 것: " + new String(open(box, phone, secret)));
    }
}
