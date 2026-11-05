import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class Quiz {
    static final List<String> log = new ArrayList<>();

    static boolean valid(String s) {
        log.add("v:" + s.strip());
        return !s.isBlank();
    }

    static boolean vip(String s) {
        log.add("p:" + s);
        return s.startsWith("V");
    }

    public static void main(String[] args) {
        String[] users = {"V1", " ", "k2"};
        int count = 0;
        for (String u : users) {
            if (valid(u) && vip(u)) count++;
        }
        assert valid("assert");
        System.out.println(count + " " + log.size());
        System.out.println(log);
        String first = Stream.of(users).filter(Quiz::valid).map(String::toLowerCase).findFirst().orElse("?");
        System.out.println(first + " " + log.size());
    }
}
