package ch46;

import static lab.Lab.*;
import static lab.Secure.rule;
import static org.apache.kafka.common.acl.AclOperation.*;
import static org.apache.kafka.common.resource.PatternType.*;
import static org.apache.kafka.common.resource.ResourceType.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import lab.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.CloseOptions;
import org.apache.kafka.common.KafkaException;

/** 비밀번호가 새 나갔어요. 이미 붙어서 읽고 있는 소비자는 무엇을 해야 끊길까요? */
public class CutOff {
    interface Act { void on(Admin boss, String user, List<org.apache.kafka.common.acl.AclBinding> rules) throws Exception; }

    static void row(Admin boss, String what, Act act) throws Exception {
        String user = "leaked-" + Integer.toHexString(new Random().nextInt(0x1000, 0x10000)), pw = Secure.password(), topic = Secure.topic(boss, "cut", 1);
        Secure.user(boss, user, pw); var rules = List.of(rule(user, TOPIC, topic, LITERAL, READ), rule(user, TOPIC, topic, LITERAL, WRITE), rule(user, GROUP, user, LITERAL, READ)); Secure.allow(boss, rules.toArray(org.apache.kafka.common.acl.AclBinding[]::new));
        try (var p = producer(Secure.as(user, pw))) { send(p, topic, 0, "A:R1", "E1"); }
        var c = consumer(user, Secure.as(user, pw));
        try {
            c.subscribe(List.of(topic)); take(c, 1);
            act.on(boss, user, rules); long t = System.nanoTime(); String how = null; double when = 0;
            while (how == null && (System.nanoTime() - t) / 1e9 < 15) try { c.poll(Duration.ofMillis(200)); c.commitSync(); } catch (Exception e) { how = e.getClass().getSimpleName(); when = (System.nanoTime() - t) / 1e9; }
            String again;                                       // 같은 이름과 옛 비밀번호로 새 접속을 만들어 봐요
            try (var a = Admin.create(config(Secure.as(user, pw, "request.timeout.ms", 4000, "default.api.timeout.ms", 5000)))) { a.describeCluster().nodes().get(6, TimeUnit.SECONDS); again = "들어감"; }
            catch (java.util.concurrent.ExecutionException e) { check(e.getCause() instanceof org.apache.kafka.common.errors.SaslAuthenticationException, "다른 까닭: " + e.getCause()); again = "거절"; }
            say("%s%s%s", wide(what, 22), wide(how == null ? "15초가 지나도 계속 읽어요" : "%.1f초 뒤 %s".formatted(when, how), 42), again);
        } finally { try { c.close(CloseOptions.timeout(Duration.ZERO)); } catch (KafkaException alreadyOut) { } }        // 쫓겨난 소비자는 인사도 못 해요
    }

    public static void main(String[] args) throws Exception {
        try (var boss = Secure.boss()) {
            say("connections.max.reauth.ms = %s", args.length == 0 ? "0 (기본값)" : args[0]);
            say("%s%s%s", wide("한 일", 22), wide("이미 붙어 있던 소비자", 42), "옛 비밀번호로 새로");
            // #region acts
            var scram = new ScramCredentialInfo(ScramMechanism.SCRAM_SHA_512, 4096);
            row(boss, "비밀번호를 바꿈", (b, user, rules) ->
                b.alterUserScramCredentials(List.of(
                    new UserScramCredentialUpsertion(user, scram, "새 것"))).all().get());
            row(boss, "계정을 지움", (b, user, rules) ->
                b.alterUserScramCredentials(List.of(
                    new UserScramCredentialDeletion(user, scram.mechanism()))).all().get());
            row(boss, "권한(ACL)을 뺌", (b, user, rules) ->
                b.deleteAcls(rules.stream().map(r -> r.toFilter()).toList()).all().get());
            // #endregion
        }
    }
}
