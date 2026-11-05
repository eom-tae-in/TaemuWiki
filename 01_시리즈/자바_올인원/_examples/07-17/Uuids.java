import java.util.UUID;
import java.security.SecureRandom;
import java.util.HexFormat;

/** UUID: 보안 식별자와 그 종류 */
public class Uuids {
    public static void main(String[] args) {
        UUID v4 = UUID.randomUUID();                            // 랜덤(내부 SecureRandom)
        System.out.println("① randomUUID = " + v4 + " (버전 " + v4.version() + ", variant " + v4.variant() + ")");
        System.out.println("   36자, 하이픈 4개, 122비트 무작위");

        // 문자열 ↔ UUID, 바이트 ↔ UUID
        UUID parsed = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        System.out.println("② fromString 버전 = " + parsed.version() + ", 상위비트 = " + Long.toHexString(parsed.getMostSignificantBits()));

        // 이름 기반(v3 = MD5): 같은 이름이면 항상 같은 UUID
        UUID name1 = UUID.nameUUIDFromBytes("user:taein".getBytes());
        UUID name2 = UUID.nameUUIDFromBytes("user:taein".getBytes());
        System.out.println("③ nameUUIDFromBytes(v" + name1.version() + "): 같은 이름 → 같은 UUID? " + name1.equals(name2) + " = " + name1);

        // UUID를 더 짧게: 16바이트를 Base64 URL로
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        String short22 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        System.out.println("④ 같은 128비트를 Base64URL로: " + short22 + " (" + short22.length() + "자, UUID 36자보다 짧음)");
    }
}
