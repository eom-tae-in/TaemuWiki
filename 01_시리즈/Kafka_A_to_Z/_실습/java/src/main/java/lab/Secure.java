package lab;

import static lab.Lab.*;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.acl.*;
import org.apache.kafka.common.resource.*;

/** 잠근 브로커(secure/start.sh)에 들어가는 손님과 권한을 만들어요. */
public final class Secure {
    private Secure() {}
    public static final String KEYS = System.getenv("RUN") + "/keys";

    // #region as
    /** 이 이름과 비밀번호로 들어가는 클라이언트의 설정 다섯 줄 */
    public static Object[] as(String user, String password, Object... more) {
        var all = new ArrayList<Object>(List.of(
            "security.protocol", "SASL_SSL",
            "ssl.truststore.type", "PEM",
            "ssl.truststore.location", KEYS + "/ca.pem",     // 이 기관이 서명한 서버만 믿어요
            "sasl.mechanism", "SCRAM-SHA-512",
            "sasl.jaas.config", """
                org.apache.kafka.common.security.scram.ScramLoginModule required
                username="%s" password="%s";""".formatted(user, password)));
        all.addAll(List.of(more));
        return all.toArray();
    }
    // #endregion

    /** 모든 것을 할 수 있는 관리자. 앱은 이것을 쓰면 안 돼요. */
    public static Admin boss() throws Exception {
        var p = new Properties(); try (var in = Files.newInputStream(Path.of(System.getenv("RUN"), "admin.properties"))) { p.load(in); }
        p.put("bootstrap.servers", local(BS)); return Admin.create(p);
    }
    public static void user(Admin boss, String name, String password) throws Exception {
        boss.alterUserScramCredentials(List.of(new UserScramCredentialUpsertion(name, new ScramCredentialInfo(ScramMechanism.SCRAM_SHA_512, 4096), password))).all().get(10, TimeUnit.SECONDS);
        await(10, "계정 " + name, () -> { try (var a = Admin.create(config(as(name, password)))) { a.describeCluster().nodes().get(5, TimeUnit.SECONDS); return true; } catch (Exception notYet) { return false; } });
    }
    public static AclBinding rule(String user, ResourceType type, String name, PatternType pattern, AclOperation op) {
        return new AclBinding(new ResourcePattern(type, name, pattern), new AccessControlEntry("User:" + user, "*", op, AclPermissionType.ALLOW));
    }
    public static void allow(Admin boss, AclBinding... rules) throws Exception { boss.createAcls(List.of(rules)).all().get(10, TimeUnit.SECONDS); Thread.sleep(300); }
    public static String topic(Admin boss, String name, int partitions) throws Exception {
        String full = "lab06-" + name + "-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000));
        boss.createTopics(List.of(new NewTopic(full, partitions, (short) 1))).all().get(10, TimeUnit.SECONDS); Thread.sleep(300); return full;
    }
    public static String password() { return UUID.randomUUID().toString(); }
}
