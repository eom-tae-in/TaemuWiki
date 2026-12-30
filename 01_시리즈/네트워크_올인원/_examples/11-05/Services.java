import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import javax.naming.*;
import javax.naming.directory.*;

/** java Services.java <DNS 서버> <SRV 이름> <고를 횟수>    SRV 레코드로 붙을 서버를 골라요 */
public class Services {
    record Srv(int priority, int weight, int port, String target) {
        static Srv parse(String line) {                         // "10 60 5432 db1.example.com."
            String[] p = line.split(" ");
            return new Srv(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3]);
        }
    }

    public static void main(String[] args) throws Exception {
        var env = new Hashtable<String, String>();
        env.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        env.put(Context.PROVIDER_URL, "dns://" + args[0]);
        Attribute found = new InitialDirContext(env).getAttributes(args[1], new String[] {"SRV"}).get("SRV");
        List<Srv> all = Collections.list(found.getAll()).stream().map(v -> Srv.parse(v.toString())).toList();
        all.forEach(System.out::println);

        var count = new TreeMap<String, Integer>();
        for (int i = 0; i < Integer.parseInt(args[2]); i++) {
            Srv s = pick(all);
            count.merge(s.target() + ":" + s.port(), 1, Integer::sum);
        }
        System.out.println(count);
    }

    /** 우선순위 숫자가 가장 작은 것들만 남기고, 그 안에서 무게만큼의 확률로 골라요 */
    static Srv pick(List<Srv> all) {
        int best = all.stream().mapToInt(Srv::priority).min().orElseThrow();
        List<Srv> group = all.stream().filter(s -> s.priority() == best).toList();
        int sum = group.stream().mapToInt(Srv::weight).sum();
        int r = ThreadLocalRandom.current().nextInt(sum);
        for (Srv s : group) {
            r -= s.weight();
            if (r < 0) return s;
        }
        throw new IllegalStateException();
    }
}
