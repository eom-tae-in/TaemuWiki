package lab;

import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.sync.RedisCommands;

import java.util.concurrent.TimeUnit;

import static lab.Lab.*;

/** 프라이머리 하나와 복제본 하나. 둘 사이의 길을 끊거나 복제본을 승격할 수 있어요. */
public final class Pair implements AutoCloseable {
    final String net = "rd-pair-" + ProcessHandle.current().pid() + "-" + System.nanoTime() % 100_000;
    public final String first, second;
    public final RedisCommands<String, String> primary, replica;
    private final RedisClient a, b;

    public Pair(String... options) {
        sh("docker", "network", "create", net);
        first = run("p", options); second = run("r", options);
        cli(second, "REPLICAOF", first.substring(0, 12), "6379");
        for (int i = 0; i < 200 && !cli(second, "INFO", "replication").contains("master_link_status:up"); i++) pause(50);
        check(cli(second, "INFO", "replication").contains("master_link_status:up"), "복제가 이어져요");
        a = RedisClient.create(RedisURI.create("127.0.0.1", port(first)));
        b = RedisClient.create(RedisURI.create("127.0.0.1", port(second)));
        primary = a.connect().sync(); replica = b.connect().sync();
    }
    private String run(String name, String... options) {
        var cmd = new java.util.ArrayList<>(java.util.List.of("docker", "run", "-d", "--rm", "--network", net,
                "--add-host", "host.docker.internal:host-gateway",
                "-p", "127.0.0.1::6379", IMAGE, "redis-server", "--save", "", "--appendonly", "no", "--protected-mode", "no",
                "--repl-diskless-sync-delay", "0"));
        cmd.addAll(java.util.List.of(options));
        String id = sh(cmd.toArray(String[]::new)).strip();
        for (int i = 0; i < 100 && !cli(id, "PING").equals("PONG"); i++) pause(50);
        return id;
    }
    /** 복제가 지나는 길을 느리게 바꿔요. 돌려받은 길을 닫으면 복제도 끊겨요. */
    public Relay slowRoad(long oneWayMicros) {
        var road = Relay.forContainers(port(first), oneWayMicros);
        cli(second, "REPLICAOF", "host.docker.internal", "" + road.port());
        for (int i = 0; i < 200 && !cli(second, "INFO", "replication").contains("master_link_status:up"); i++) pause(50);
        check(cli(second, "INFO", "replication").contains("master_link_status:up"), "느린 길로 이어져요");
        return road;
    }
    static int port(String id) {
        String bound = sh("docker", "port", id, "6379/tcp").lines().findFirst().orElseThrow();
        return Integer.parseInt(bound.substring(bound.lastIndexOf(':') + 1));
    }
    public static String cli(String id, String... args) {
        var cmd = new java.util.ArrayList<>(java.util.List.of("docker", "exec", id, "redis-cli"));
        cmd.addAll(java.util.List.of(args));
        return sh(cmd.toArray(String[]::new)).strip();
    }
    /** 복제본이 더는 새 쓰기를 못 받게 해요. 복제본 쪽 연결을 모두 끊고 다른 곳을 보게 해요. */
    public void cutReplication() {
        // 복제본이 받은 데이터는 그대로 두고, 이어지지 않는 주소를 보게 해요
        cli(second, "CONFIG", "SET", "replica-serve-stale-data", "yes");
        cli(second, "REPLICAOF", "192.0.2.1", "6379");
    }
    /** 프라이머리를 죽이고 복제본을 새 프라이머리로 세워요. */
    public RedisCommands<String, String> failover() {
        sh("docker", "kill", first);
        cli(second, "REPLICAOF", "NO", "ONE");
        return replica;
    }
    @Override public void close() {
        a.shutdown(0, 1, TimeUnit.SECONDS); b.shutdown(0, 1, TimeUnit.SECONDS);
        sh("docker", "stop", "-t", "1", second);
        sh("docker", "stop", "-t", "1", first);
        sh("docker", "network", "rm", net);
    }
}
