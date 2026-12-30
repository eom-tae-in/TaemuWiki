import java.util.*;

/** 07-02: 공유기가 적어 두는 NAT 표를 흉내 내요. 바깥 포트를 고르고, 돌아온 패킷의 주인을 찾아요. */
public class NaptTable {
    record Endpoint(String ip, int port) { public String toString() { return ip + ":" + port; } }
    record Flow(Endpoint source, Endpoint destination) {}

    static class Router {
        final String publicIp;
        final Map<Flow, Endpoint> outgoing = new LinkedHashMap<>();   // 안쪽 연결 -> 바깥 주소
        final Map<Flow, Endpoint> incoming = new HashMap<>();         // 돌아온 패킷 -> 안쪽 주소
        int nextPort = 40000;

        Router(String publicIp) { this.publicIp = publicIp; }

        /** 안에서 밖으로: 표에 있으면 그대로 쓰고, 없으면 새로 적어요. */
        Flow translateOut(Flow packet) {
            Endpoint outside = outgoing.computeIfAbsent(packet, p -> {
                Endpoint candidate = new Endpoint(publicIp, p.source().port());             // 되도록 원래 포트를 써요
                while (incoming.containsKey(new Flow(p.destination(), candidate)))          // 같은 상대에게 이미 쓰고 있으면 다른 포트
                    candidate = new Endpoint(publicIp, nextPort++);
                incoming.put(new Flow(p.destination(), candidate), p.source());
                return candidate;
            });
            return new Flow(outside, packet.destination());
        }

        /** 밖에서 안으로: 표에 없으면 보낼 곳을 몰라요. */
        Optional<Flow> translateIn(Flow packet) {
            return Optional.ofNullable(incoming.get(packet)).map(inside -> new Flow(packet.source(), inside));
        }
    }

    public static void main(String[] args) {
        var router = new Router("203.0.113.7");
        var web = new Endpoint("198.51.100.80", 443);
        var other = new Endpoint("198.51.100.81", 443);

        System.out.println("나가는 패킷");
        for (Flow f : List.of(
                new Flow(new Endpoint("192.168.0.10", 5000), web),
                new Flow(new Endpoint("192.168.0.11", 5000), web),        // 같은 포트, 같은 상대 -> 바꿔야 해요
                new Flow(new Endpoint("192.168.0.11", 5001), web),
                new Flow(new Endpoint("192.168.0.12", 5000), other)))     // 같은 포트지만 상대가 달라요 -> 그대로 써도 돼요
            System.out.printf("  %-18s -> %-18s  =>  %s%n", f.source(), f.destination(), router.translateOut(f).source());

        System.out.println("돌아온 패킷");
        for (Flow f : List.of(
                new Flow(web, new Endpoint("203.0.113.7", 5000)),
                new Flow(web, new Endpoint("203.0.113.7", 40000)),
                new Flow(other, new Endpoint("203.0.113.7", 5000)),
                new Flow(new Endpoint("198.51.100.99", 443), new Endpoint("203.0.113.7", 5000))))   // 말을 건 적 없는 상대
            System.out.printf("  %-18s -> %-18s  =>  %s%n", f.source(), f.destination(),
                    router.translateIn(f).map(x -> x.destination().toString()).orElse("기록이 없어요. 버려요"));
    }
}
