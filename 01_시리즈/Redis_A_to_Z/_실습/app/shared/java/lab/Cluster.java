package lab;

import java.util.*;

import static lab.Lab.*;

/** 주 노드 셋(원하면 복제본 하나씩)으로 된 클러스터. 컨테이너 하나 안의 프로세스들이에요. */
public final class Cluster implements AutoCloseable {
    public final Box box; public final int[] nodes;

    /** spare는 클러스터에 아직 안 넣은 빈 서버의 수예요. */
    public Cluster(int replicas, int spare, String... options) {
        int in = 3 * (1 + replicas); box = new Box(in + spare); nodes = box.ports;
        for (int p : nodes) box.redis(p, Box.with(new String[]{"--cluster-enabled", "yes", "--cluster-config-file", "nodes.conf", "--cluster-node-timeout", "1000",
                "--cluster-announce-ip", "127.0.0.1"}, options));
        var cmd = new ArrayList<>(List.of("redis-cli", "--cluster", "create"));
        for (int i = 0; i < in; i++) cmd.add("127.0.0.1:" + nodes[i]);
        cmd.addAll(List.of("--cluster-replicas", "" + replicas, "--cluster-yes"));
        box.run(cmd.toArray(String[]::new));
        for (int i = 0; i < in; i++) { int p = nodes[i]; Box.waitFor(() -> cli(p, "CLUSTER", "INFO").contains("cluster_state:ok"), "클러스터가 준비돼요"); }
        for (int i = 3; i < in; i++) { int p = nodes[i]; Box.waitFor(() -> cli(p, "INFO", "replication").contains("master_link_status:up"), "복제가 이어져요"); }
    }
    public String cli(int port, String... args) { return box.cli(port, args); }
    /** 이 키를 맡은 주 노드의 포트. from에게 물어요. */
    public int owner(int from, String key) {
        int slot = Integer.parseInt(cli(from, "CLUSTER", "KEYSLOT", key));
        for (String l : cli(from, "CLUSTER", "NODES").split("\n")) {
            String[] w = l.split(" "); if (!w[2].contains("master") || w[2].contains("fail")) continue;
            for (int i = 8; i < w.length; i++) {
                if (w[i].startsWith("[")) continue;
                String[] r = w[i].split("-"); int a = Integer.parseInt(r[0]), b = Integer.parseInt(r[r.length - 1]);
                if (slot >= a && slot <= b) return Integer.parseInt(w[1].split("@")[0].split(":")[1]);
            }
        }
        return 0;
    }
    public String id(int port) { return cli(port, "CLUSTER", "MYID"); }
    /** 이 서버가 그 오류로 답한 횟수(INFO errorstats). */
    public int errors(int port, String kind) {
        for (String l : cli(port, "INFO", "errorstats").split("\n")) if (l.startsWith("errorstat_" + kind + ":")) return Integer.parseInt(l.strip().split("count=")[1]);
        return 0;
    }
    /** 슬롯 하나를 통째로 옮겨요. redis-cli가 하는 순서와 같아요. */
    public void move(int slot, int from, int to) {
        String a = id(from), b = id(to);
        cli(to, "CLUSTER", "SETSLOT", "" + slot, "IMPORTING", a); cli(from, "CLUSTER", "SETSLOT", "" + slot, "MIGRATING", b);
        for (String keys; !(keys = cli(from, "CLUSTER", "GETKEYSINSLOT", "" + slot, "100")).isEmpty(); )
            for (String k : keys.split("\n")) cli(from, "MIGRATE", "127.0.0.1", "" + to, k, "0", "5000");
        for (int p : new int[]{to, from}) cli(p, "CLUSTER", "SETSLOT", "" + slot, "NODE", b);
    }
    @Override public void close() { box.close(); }
}
