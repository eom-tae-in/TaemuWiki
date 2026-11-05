import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Quiz {
    record Money(long won) { }

    static final class Member {                       // 엔티티: 식별자로 같음을 판단
        final String id;
        String name;

        Member(String id, String name) {
            this.id = id;
            this.name = name;
        }

        @Override public boolean equals(Object o) { return o instanceof Member m && m.id.equals(id); }
        @Override public int hashCode() { return id.hashCode(); }
    }

    static final class Order {                        // 애그리거트 루트: 줄은 루트를 통해서만
        private final List<Money> lines = new ArrayList<>();

        void add(Money m) {
            if (total() + m.won() > 100_000) throw new IllegalStateException("한도 초과");
            lines.add(m);
        }

        long total() { return lines.stream().mapToLong(Money::won).sum(); }

        List<Money> lines() { return List.copyOf(lines); }
    }

    public static void main(String[] args) {
        System.out.println(new Money(1000).equals(new Money(1000)) + " " + new Member("m1", "kim").equals(new Member("m1", "lee"))
                + " " + new Member("m1", "kim").equals(new Member("m2", "kim")));

        Set<Member> members = new HashSet<>();
        Member a = new Member("m1", "kim");
        members.add(a);
        a.name = "park";
        System.out.println(members.contains(new Member("m1", "x")) + " " + members.size());

        Order o = new Order();
        o.add(new Money(60_000));
        try {
            o.lines().add(new Money(90_000));
        } catch (UnsupportedOperationException e) {
            System.out.print("UOE ");
        }
        try {
            o.add(new Money(50_000));
        } catch (IllegalStateException e) {
            System.out.print(e.getMessage() + " ");
        }
        System.out.println(o.total());
    }
}
