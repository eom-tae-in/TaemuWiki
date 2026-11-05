import java.util.*;

/** 실제 스택 트레이스의 여러 모양: 람다·스트림·생성자·중첩 클래스·원인·억제 */
public class ReadTrace {
    record Customer(String name, Address address) {}
    record Address(String city) {}

    static class Report {
        final List<String> lines = new ArrayList<>();
        Report(List<Customer> customers) {                       // 생성자 → <init>
            customers.stream()
                     .map(c -> c.address().city().toUpperCase())  // 람다 → lambda$new$0
                     .forEach(lines::add);
        }
    }

    static Report build(List<Customer> cs) {
        try { return new Report(cs); }
        catch (NullPointerException e) {
            IllegalStateException wrapped = new IllegalStateException("리포트 생성 실패 (고객 " + cs.size() + "명)", e);
            wrapped.addSuppressed(new RuntimeException("임시 파일 정리 실패"));
            throw wrapped;
        }
    }

    public static void main(String[] args) {
        List<Customer> cs = List.of(new Customer("태인", new Address("서울")), new Customer("민수", null));
        build(cs);
    }
}
