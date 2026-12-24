import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.time.Duration;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.serialization.StringDeserializer;

public class GroupProbe {
    static final String TOPIC = "lab06-group";

    static List<Integer> stable(Admin admin, String g, int n,
                                List<Future<?>> jobs) throws Exception {
        long started = System.nanoTime();
        while (System.nanoTime() - started < 65_000_000_000L) {
            for (var f : jobs) if (f.isDone()) f.get();
            try {
                var desc = admin.describeConsumerGroups(List.of(g)).all()
                        .get(5, TimeUnit.SECONDS).get(g);
                var members = desc.members();
                var counts = members.stream().map(m ->
                        m.assignment().topicPartitions().size()).sorted().toList();
                var all = members.stream().flatMap(m ->
                        m.assignment().topicPartitions().stream()).toList();
                if (members.size() == n && desc.groupState().toString().equalsIgnoreCase("stable")
                        && all.size() == 3 && new HashSet<>(all).size() == 3)
                    return counts;
            } catch (ExecutionException ex) {
                if (!(ex.getCause() instanceof
                        org.apache.kafka.common.errors.GroupIdNotFoundException)) throw ex;
            }
            Thread.sleep(250);
        }
        throw new AssertionError("group did not stabilize");
    }

    public static void main(String[] args) throws Exception {
        String bs = args[0], protocol = args[1];
        if (!bs.matches("127[.]0[.]0[.]1:[0-9]+")) throw new IllegalArgumentException();
        String g = "lab06-" + protocol + "-" + UUID.randomUUID();
        var p = new Properties();
        p.put("bootstrap.servers", bs);
        p.put("group.id", g);
        p.put("group.protocol", protocol);
        p.put("allow.auto.create.topics", "false");
        p.put("enable.auto.commit", "false");
        var jobs = new ArrayList<Future<?>>();
        var flags = new ArrayList<AtomicBoolean>();
        var pool = Executors.newFixedThreadPool(4);
        try (var admin = Admin.create(Map.of("bootstrap.servers", bs))) {
            for (int i = 0; i < 4; i++) {
                var stop = new AtomicBoolean();
                flags.add(stop);
                jobs.add(pool.submit(() -> {
                    try (var c = new KafkaConsumer<String,String>(p,
                            new StringDeserializer(), new StringDeserializer())) {
                        c.subscribe(List.of(TOPIC));
                        while (!stop.get()) c.poll(Duration.ofMillis(200));
                    }
                }));
            }
            var a = stable(admin, g, 4, jobs);
            flags.get(0).set(true);
            jobs.get(0).get(20, TimeUnit.SECONDS);
            var b = stable(admin, g, 3, jobs);
            System.out.println(protocol + " four=" + a + " three=" + b);
            if (!a.equals(List.of(0,1,1,1)) || !b.equals(List.of(1,1,1)))
                throw new AssertionError("check partition count and group");
        } finally {
            flags.forEach(x -> x.set(true));
            pool.shutdown();
            if (!pool.awaitTermination(30, TimeUnit.SECONDS)) pool.shutdownNow();
            for (var f : jobs) f.get(5, TimeUnit.SECONDS);
        }
    }
}
