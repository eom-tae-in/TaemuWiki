package moduta;

import java.time.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** 하루의 일 하나를 맡는 프로세스. 정한 자리에서 진짜로 꺼져요. args: DB, 토픽, 맡은 일, 꺼질 자리 */
class Station {
    static String stopAt; static final Instant BACK = FeeTable.at("10:15:37");
    static void stop(String here) { if (here.equals(stopAt)) { System.out.println("꺼짐"); System.out.flush(); Runtime.getRuntime().halt(1); } }

    public static void main(String[] args) throws Exception {
        var db = new Db(args[0]); var topic = new Topic(args[1]); stopAt = args[3];
        switch (args[2].split(" ")[0]) {
            case "요금" -> {
                var now = FeeTable.at(args[2].split(" ")[1] + ":00"); var c = new Charger(db);
                int n = db.tx.execute(s -> { int k = c.charge("R1", now); stop("요금을 넣고 커밋 전"); return k; });
                stop("요금을 커밋한 뒤"); System.out.println("요금 " + n + "구간");
            }
            case "반납" -> { var r = new Returning(db); r.beforeCommit = () -> stop("반납을 적고 커밋 전"); r.returned("R1", BACK); stop("반납을 커밋한 뒤"); System.out.println("반납"); }
            case "릴레이" -> { var r = new Relay(db, topic); r.afterSend = () -> stop("소식을 보내고 표시 전"); int n = 0, k; while ((k = r.once()) > 0) n += k; System.out.println("보냄 " + n); }
            case "보상" -> {
                var w = new Rewards(db) { @Override void addToWallet(int points) { super.addToWallet(points); stop("보상을 주고 커밋 전"); } };
                try (var c = Topic.consumer("rewards-" + topic.name, "group.instance.id", "one")) {
                    c.subscribe(List.of(topic.name)); long quiet = System.nanoTime() + 6_000_000_000L; var got = new AtomicInteger();
                    while (System.nanoTime() < quiet && got.get() == 0 || System.nanoTime() < quiet - 4_500_000_000L) {
                        for (var r : c.poll(Duration.ofMillis(200))) { var said = w.accept(Reward.of(r.value())); stop("보상을 커밋한 뒤"); System.out.println("판정 " + said); got.incrementAndGet(); }
                        c.commitSync();
                    }
                }
                System.out.println("보상 끝");
            }
            default -> throw new IllegalArgumentException(args[2]);
        }
        System.exit(0);
    }
}
