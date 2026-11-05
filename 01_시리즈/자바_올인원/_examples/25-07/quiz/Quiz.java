import java.util.List;
import java.util.Optional;

public class Quiz {
    public static void main(String[] args) {
        Optional<String> a = Optional.ofNullable(null);
        System.out.println(a.map(String::length).orElse(-1) + " " + a.isEmpty());

        Optional<String> b = Optional.of("kim");
        System.out.println(b.map(s -> (String) null).isPresent() + " " + b.filter(s -> s.startsWith("k")).orElseThrow());

        System.out.println(Optional.empty().equals(Optional.ofNullable(null)) + " " + Optional.of(List.of()).isPresent() + " "
                + (Optional.empty() == Optional.ofNullable(null)));
    }
}
