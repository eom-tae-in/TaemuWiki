import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** VLAN을 아는 스위치를 메모리 안에서 흉내 내요. 주소는 (VLAN, MAC)으로 배우고, 같은 VLAN의 포트로만 보내요. */
public class VlanSwitch {
    record Port(String name, boolean trunk, int vlan) {}          // 액세스 포트만 vlan을 써요
    record Frame(String src, String dst, Integer tag) {}          // tag가 null이면 태그 없는 프레임

    final Map<String, Port> ports = new LinkedHashMap<>();
    final Map<String, String> table = new HashMap<>();            // "10/aa" -> 포트 이름

    void access(String name, int vlan) { ports.put(name, new Port(name, false, vlan)); }
    void trunk(String name) { ports.put(name, new Port(name, true, 0)); }

    List<String> receive(String in, Frame f) {
        Port from = ports.get(in);
        if (!from.trunk && f.tag != null) return List.of("버림: 액세스 포트에 태그가 붙은 프레임");
        if (from.trunk && f.tag == null) return List.of("버림: 이 예제의 트렁크는 태그가 꼭 있어야 해요");
        int vlan = from.trunk ? f.tag : from.vlan;
        table.put(vlan + "/" + f.src, in);
        String known = table.get(vlan + "/" + f.dst);
        List<String> out = new ArrayList<>();
        for (Port p : ports.values()) {
            if (p.name.equals(in)) continue;
            if (known != null && !known.equals(p.name)) continue;
            if (p.trunk) out.add(p.name + "(태그 " + vlan + ")");
            else if (p.vlan == vlan) out.add(p.name + "(태그 뗌)");
        }
        return out;
    }

    public static void main(String[] args) {
        VlanSwitch s = new VlanSwitch();
        s.access("p1", 10); s.access("p2", 10); s.access("p3", 20); s.trunk("p4");
        System.out.println("p1, p2: VLAN 10  /  p3: VLAN 20  /  p4: 트렁크\n");
        show(s, "p1", new Frame("aa", "ff", null), "A가 브로드캐스트");
        show(s, "p2", new Frame("bb", "aa", null), "B가 A에게");
        show(s, "p1", new Frame("aa", "bb", null), "A가 B에게");
        show(s, "p3", new Frame("cc", "aa", null), "VLAN 20의 C가 A에게");
        show(s, "p4", new Frame("dd", "ff", 20), "트렁크로 VLAN 20 브로드캐스트가 옴");
        show(s, "p1", new Frame("aa", "cc", 20), "A가 스스로 태그 20을 붙여 보냄");
        System.out.println("\n배운 주소: " + new java.util.TreeMap<>(s.table));
    }

    static void show(VlanSwitch s, String in, Frame f, String what) {
        System.out.printf("%-3s %-32s -> %s%n", in, what, s.receive(in, f));
    }
}
