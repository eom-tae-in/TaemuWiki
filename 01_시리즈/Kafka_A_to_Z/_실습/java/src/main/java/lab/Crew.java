package lab;

import static lab.Lab.*;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.TopicPartition;

/** 같은 그룹의 소비자 여러 명을 스레드로 띄워요. 누가 무엇을 맡고 언제 내려놓았는지 적어 둬요. */
public final class Crew implements AutoCloseable {
    public interface Work { void on(Member member, ConsumerRecord<String, String> record) throws Exception; }

    /** 소비자 한 명. KafkaConsumer는 자기 스레드에서만 만져요. */
    public final class Member {
        public final String name;
        public final Set<Integer> holds = new ConcurrentSkipListSet<>();
        public final Queue<String> diary = new ConcurrentLinkedQueue<>();
        public volatile int got, given, taken;                      // 받은 건수, 새로 받은 파티션 수, 내려놓은 파티션 수
        volatile boolean stop, vanish;
        Thread thread; public volatile Exception failed;
        public KafkaConsumer<String, String> consumer;

        Member(String name) { this.name = name; }

        void run(Object[] settings) {
            var c = consumer(group, settings); consumer = c;
            try {
                c.subscribe(List.of(topic), new ConsumerRebalanceListener() {
                    @Override public void onPartitionsAssigned(Collection<TopicPartition> p) { given += p.size(); p.forEach(tp -> holds.add(tp.partition())); if (!p.isEmpty()) diary.add("받음 " + ids(p)); }
                    @Override public void onPartitionsRevoked(Collection<TopicPartition> p) { taken += p.size(); p.forEach(tp -> holds.remove(tp.partition())); if (!p.isEmpty()) diary.add("내려놓음 " + ids(p)); }
                    @Override public void onPartitionsLost(Collection<TopicPartition> p) { taken += p.size(); p.forEach(tp -> holds.remove(tp.partition())); if (!p.isEmpty()) diary.add("잃음 " + ids(p)); }
                });
                while (!stop) {
                    var records = c.poll(Duration.ofMillis(100));
                    for (var r : records) { work.on(this, r); got++; }
                    if (!records.isEmpty()) c.commitSync();
                }
            } catch (Exception e) { failed = e; }
            finally { if (vanish) c.close(CloseOptions.groupMembershipOperation(CloseOptions.GroupMembershipOperation.REMAIN_IN_GROUP).withTimeout(Duration.ZERO)); else c.close(); }
        }
        /** 정해진 절차대로 그룹에서 나가요. */
        public void leave() throws Exception { stop = true; thread.join(30_000); if (failed != null) throw failed; }
        /** 인사 없이 사라져요(그룹에 나간다고 알리지 않아요). */
        public void vanish() throws Exception { vanish = true; leave(); }
        @Override public String toString() { return name + holds; }
    }

    public final String topic, group;
    final Work work;
    final Object[] settings;
    public final List<Member> members = new CopyOnWriteArrayList<>();

    public Crew(String topic, String group, Work work, Object... settings) { this.topic = topic; this.group = group; this.work = work; this.settings = settings; }

    /** 한 명을 더해요. extra는 이 사람만의 설정이에요. */
    public Member join(String name, Object... extra) {
        var m = new Member(name); members.add(m);
        var all = new ArrayList<>(List.of(settings)); all.addAll(List.of(extra));
        m.thread = new Thread(() -> m.run(all.toArray()), name); m.thread.setDaemon(true); m.thread.start();
        return m;
    }

    /** 파티션 count개가 빠짐없이, 겹치지 않게 나눠지고 그룹이 안정될 때까지 기다려요. */
    public void settle(int alive, int count) throws Exception {
        try (var admin = admin()) {
            await(60, alive + "명이 자리 잡기", () -> {
                for (var m : members) if (m.failed != null) throw m.failed;
                try {
                    var d = admin.describeConsumerGroups(List.of(group)).all().get(10, TimeUnit.SECONDS).get(group);
                    var held = d.members().stream().flatMap(m -> m.assignment().topicPartitions().stream()).toList();
                    var mine = members.stream().filter(m -> !m.stop).flatMap(m -> m.holds.stream()).toList();
                    return d.members().size() == alive && d.groupState().toString().equalsIgnoreCase("stable") && held.size() == count && new HashSet<>(held).size() == count
                            && mine.size() == count && new HashSet<>(mine).size() == count;
                } catch (ExecutionException notYet) { return false; }
            });
        }
    }

    public String board() { return members.stream().filter(m -> !m.stop).map(Member::toString).collect(Collectors.joining(", ")); }
    static String ids(Collection<TopicPartition> p) { return p.stream().map(TopicPartition::partition).sorted().toList().toString(); }

    @Override public void close() throws Exception { for (var m : members) m.stop = true; for (var m : members) m.thread.join(30_000); }
}
