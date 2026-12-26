package ch62;

import static kit.Kit.*;
import static ride.Ride.*;

import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.Connection;
import java.time.Instant;
import java.util.*;
import org.springframework.security.oauth2.jwt.*;
import ride.*;

/** 서명 키가 새어 나간 날을 연습해요. 사람, 돈, 시각은 모두 지어냈고 키는 켤 때마다 새로 만들어요. */
public class Drill {
    final Connection db; final Map<String, RSAKey> trusted = new LinkedHashMap<>(); RSAKey now; int minute = 0; Path kept;
    static final int[] W = {34, 14, 14, 14};

    Drill(String name) {
        db = h2(name); sql(db, "DROP ALL OBJECTS",
            "CREATE TABLE issued (jti VARCHAR(40) PRIMARY KEY, sub VARCHAR(8), client VARCHAR(12), device VARCHAR(12))",
            "CREATE TABLE decision (no INT AUTO_INCREMENT PRIMARY KEY, at_min INT, jti VARCHAR(40), sub VARCHAR(8), action VARCHAR(10), object VARCHAR(8), status INT)",
            "CREATE TABLE ledger (no INT AUTO_INCREMENT PRIMARY KEY, object VARCHAR(8), amount INT, why VARCHAR(20))", "CREATE TABLE feature (name VARCHAR(10) PRIMARY KEY, enabled BOOLEAN)", "INSERT INTO feature VALUES ('REFUND', TRUE), ('READ', TRUE)");
        rotate();
    }
    void rotate() { now = Keys.newKey(); trusted.put(now.getKeyID(), now); }

    /** 인가 서버가 정식으로 내준 토큰. 번호를 장부에 적어요. */
    String issue(String who, String client, String device) { String t = sign(now, who, client); write(db, "INSERT INTO issued VALUES (?,?,?,?)", jti(t), who, client, device); return t; }
    static String sign(RSAKey k, String who, String client) { return Mint.token(new Keys().encoder(new ImmutableJWKSet<>(new JWKSet(k))), s -> { s.sub = who; s.client = client; }); }
    static String jti(String t) { try { return com.nimbusds.jwt.SignedJWT.parse(t).getJWTClaimsSet().getJWTID(); } catch (Exception e) { throw new IllegalStateException(e); } }

    /** API 하나. 서명을 확인하고, 스위치를 보고, 일을 하고, 적어요. */
    int call(String token, String action, String object, int amount) {
        String id = jti(token), who = null; int status = 401;
        for (RSAKey k : trusted.values()) try { var d = NimbusJwtDecoder.withPublicKey(k.toRSAPublicKey()).validateType(false).build(); d.setJwtValidator(new JwtTimestampValidator()); who = d.decode(token).getSubject(); status = 200; break; } catch (Exception e) { /* 다음 키 */ }
        if (status == 200 && rows(db, "SELECT name FROM feature WHERE name=? AND enabled", action).isEmpty()) status = 503;
        if (status == 200 && action.equals("REFUND")) write(db, "INSERT INTO ledger (object, amount, why) VALUES (?,?,'환불')", object, -amount);
        write(db, "INSERT INTO decision (at_min, jti, sub, action, object, status) VALUES (?,?,?,?,?,?)", minute, id, who == null ? "?" : who, action, object, status); return status;
    }

    // #region limit
    /** 되돌릴 수 없는 일부터 꺼요. 자전거를 타고 내리는 일은 그대로예요. */
    void limit() {
        write(db, "UPDATE feature SET enabled = FALSE WHERE name = 'REFUND'");
    }
    // #endregion
    // #region keep
    /** 고치기 전에 복사하고, 복사본의 해시와 사람, 시각을 적어요. */
    String keep(String who) throws Exception {
        kept = Files.createTempFile("as-evidence", ".txt");
        kept.toFile().deleteOnExit();
        Files.write(kept, rows(db, "SELECT no || ',' || at_min || ',' || jti "
                + "|| ',' || sub || ',' || action || ',' || object || ',' "
                + "|| status FROM decision ORDER BY no"));
        String hash = HexFormat.of().formatHex(MessageDigest
                .getInstance("SHA-256").digest(Files.readAllBytes(kept)));
        return Files.readAllLines(kept).size() + "줄, " + who + ", "
                + Instant.now() + ", " + hash;
    }
    // #endregion
    // #region replace
    /** 새어 나간 키는 겹치는 기간 없이 버려요. */
    void replaceNow(String leaked) {
        rotate();
        trusted.remove(leaked);
    }
    // #endregion
    // #region scope
    /** 서명은 맞는데 우리가 내준 적이 없는 번호. 위조한 토큰이에요. */
    List<String> suspicious() {
        return rows(db, "SELECT sub || ' ' || action || ' ' || object "
                + "FROM decision WHERE status = 200 "
                + "AND jti NOT IN (SELECT jti FROM issued) ORDER BY no");
    }
    // #endregion
    // #region settle
    /** 지우지 않고 반대 줄을 더해요. 무슨 일이 있었는지 남아야 하니까요. */
    int settle() {
        return write(db, "INSERT INTO ledger (object, amount, why) "
                + "SELECT object, -amount, '사고로 되돌림' FROM ledger l "
                + "WHERE why = '환불' AND object IN (SELECT object FROM decision "
                + "WHERE action = 'REFUND' AND status = 200 "
                + "AND jti NOT IN (SELECT jti FROM issued))");
    }
    // #endregion
    int sum() { return Integer.parseInt(rows(db, "SELECT COALESCE(SUM(amount), 0) FROM ledger").get(0)); }

    String app, manager; RSAKey leaked;
    /** 사고 전 하루: 진짜 이용과 훔친 키로 한 일이 섞여 있어요. */
    void morning() {
        app = issue("u1", "mobile", "phone-1"); manager = issue("m1", "portal", "desk-1"); leaked = now;
        call(app, "READ", "R1", 0); call(manager, "REFUND", "R7", 5000); minute = 12; call(sign(leaked, "m1", "portal"), "REFUND", "R2", 30000); call(sign(leaked, "u2", "mobile"), "READ", "R2", 0); call(sign(leaked, "u5", "mobile"), "READ", "R5", 0); call(app, "READ", "R1", 0); minute = 40;
    }
    void step(String name) { String forged = sign(leaked, "m1", "portal"); int refund = probe(forged, "REFUND"), read = probe(forged, "READ"), real = probe(app, "READ"); row(W, name, refund, read, real); }
    /** 기록과 장부를 건드리지 않고 지금 통하는지만 봐요. */
    int probe(String t, String action) { try { db.setAutoCommit(false); int s = call(t, action, "R0", 1); db.rollback(); db.setAutoCommit(true); return s; } catch (Exception e) { throw new IllegalStateException(e); } }

    public static void main(String[] args) throws Exception {
        var d = new Drill("ch62"); d.morning(); row(W, "09:40 키가 공개된 것을 앎", "위조로 환불", "위조로 보기", "진짜 앱"); d.step("아무것도 안 함");
        d.limit(); d.minute = 42; d.step("1 환불과 권한 주기를 끔"); String proof = d.keep("담당 A"); d.minute = 45; d.step("2 기록을 복사해 둠"); d.replaceNow(d.leaked.getKeyID()); d.minute = 50; d.step("3 키를 바로 바꿈"); d.app = d.issue("u1", "mobile", "phone-1"); d.step("  앱이 갱신해서 새 토큰");
        say(""); say("복사본: %s", proof.replaceAll("(\\d+줄, [^,]+), ([^,]+), (.{8}).*", "$1, 시각과 해시를 함께 적음")); say("4 내준 적 없는 번호로 한 일"); for (String s : d.suspicious()) say("    %s", s); int before = d.sum(); int n = d.settle(); say("5 환불 장부의 합: %,d원, 반대 줄 %d개를 더한 뒤 %,d원", before, n, d.sum());
        write(d.db, "UPDATE feature SET enabled = TRUE WHERE name = 'REFUND'"); d.manager = d.issue("m1", "portal", "desk-1"); say("6 다시 연 뒤: 진짜 관리자의 환불 %d, 위조한 토큰의 환불 %d", d.probe(d.manager, "REFUND"), d.probe(sign(d.leaked, "m1", "portal"), "REFUND"));

        int[] v = {34, 18, 18, 20}; say(""); row(v, "대응하는 방법", "더 통한 시간", "찾은 위조 요청", "되돌린 환불");
        // #region usual
        var a = new Drill("ch62a");
        a.morning();
        a.rotate();                                  // 옛 키도 1시간 믿음
        a.minute = 100;
        a.trusted.remove(a.leaked.getKeyID());
        // #endregion
        row(v, "평소 교체처럼 1시간 겹침", "60분", a.suspicious().size() + "건", "%,d원".formatted(back(a)));
        // #region erase
        var b = new Drill("ch62b");
        b.morning();
        write(b.db, "DELETE FROM decision");         // "깨끗이 다시 시작하자"
        b.replaceNow(b.leaked.getKeyID());
        // #endregion
        row(v, "기록을 지우고 다시 켬", "0분", b.suspicious().size() + "건", "%,d원".formatted(back(b)));
        row(v, "연습한 차례", "10분 (환불은 0분)", d.suspicious().size() + "건", "30,000원");

        var s = new Drill("ch62s"); for (int i = 0; i < 100; i++) s.issue("u" + i % 40, i % 5 == 0 ? "portal" : i % 5 == 1 ? "partner" : "mobile", "dev" + i); say(""); int[] h = {34, 16}; row(h, "살아 있는 로그인 100개 가운데", "끊기는 것");
        String one = "SELECT COUNT(*) FROM issued WHERE "; row(h, "기기 하나 (dev3)", rows(s.db, one + "device = 'dev3'").get(0)); row(h, "사람 하나 (u3)", rows(s.db, one + "sub = 'u3'").get(0)); row(h, "앱 하나 (partner)", rows(s.db, one + "client = 'partner'").get(0)); row(h, "서명 키", rows(s.db, one + "TRUE").get(0));
    }
    static int back(Drill d) { int before = d.sum(); d.settle(); return d.sum() - before; }
}
