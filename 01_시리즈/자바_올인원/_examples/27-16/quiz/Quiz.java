import java.util.List;

public class Quiz {
    sealed interface Animal permits Dog, Cat { }
    record Dog(String name) implements Animal { }
    record Cat(int lives) implements Animal { }

    static String describe(Animal a) {
        return switch (a) {
            case Dog(var n) when n.isBlank() -> "nameless dog";
            case Dog(var n) -> "dog " + n.strip();
            case Cat c -> "cat " + c.lives();
        };
    }

    public static void main(String[] args) {
        var animals = List.of(new Dog("  bori "), new Cat(9), new Dog(" "));
        System.out.println(animals.stream().map(Quiz::describe).toList());
        String tb = """
            a
            b""";
        System.out.println(tb.lines().count() + " " + "ab".repeat(2) + " " + animals.reversed().getFirst());
    }
}
