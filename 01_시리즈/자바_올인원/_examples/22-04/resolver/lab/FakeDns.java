package lab;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.net.spi.InetAddressResolver;
import java.net.spi.InetAddressResolverProvider;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/** JDK 18+ 이름 해석기 SPI(JEP 418)로 끼워 넣은 가짜 DNS. 몇 번 물어봤는지 기록해요. */
public class FakeDns extends InetAddressResolverProvider {
    public static final Map<String, String> RECORDS = new ConcurrentHashMap<>();
    public static final List<String> LOG = Collections.synchronizedList(new ArrayList<>());
    public static volatile boolean down;

    @Override
    public InetAddressResolver get(Configuration configuration) {
        InetAddressResolver builtin = configuration.builtinResolver();
        return new InetAddressResolver() {
            @Override
            public Stream<InetAddress> lookupByName(String host, LookupPolicy policy) throws UnknownHostException {
                LOG.add(host);
                if (host.equals("localhost")) return builtin.lookupByName(host, policy);
                if (down) throw new UnknownHostException(host + ": DNS 서버 응답 없음");
                String ip = RECORDS.get(host);
                if (ip == null) throw new UnknownHostException(host + ": 그런 이름 없음");
                byte[] b = new byte[4];
                String[] p = ip.split("\\.");
                for (int i = 0; i < 4; i++) b[i] = (byte) Integer.parseInt(p[i]);
                return Stream.of(InetAddress.getByAddress(host, b));
            }

            @Override
            public String lookupByAddress(byte[] addr) throws UnknownHostException {
                LOG.add("역방향 " + (addr[0] & 0xff) + "." + (addr[1] & 0xff) + "." + (addr[2] & 0xff) + "." + (addr[3] & 0xff));
                for (var e : RECORDS.entrySet()) if (e.getValue().equals((addr[0] & 0xff) + "." + (addr[1] & 0xff) + "." + (addr[2] & 0xff) + "." + (addr[3] & 0xff))) return e.getKey();
                throw new UnknownHostException();
            }
        };
    }

    @Override
    public String name() { return "미니 DNS"; }
}
