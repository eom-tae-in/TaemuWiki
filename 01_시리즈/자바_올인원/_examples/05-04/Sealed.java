import java.util.*;

/** sealed 계층의 기본: permits, final / sealed / non-sealed, 리플렉션, 완전한 switch */
public class Sealed {

    // ① 닫힌 계층: Shape를 구현할 수 있는 건 이 셋뿐
    sealed interface Shape permits Circle, Square, Polygon {}

    record Circle(double r) implements Shape {}               // record는 암묵적 final
    record Square(double side) implements Shape {}
    sealed static abstract class Polygon implements Shape     // 다시 닫기 (sealed)
            permits Triangle, FreePolygon {}
    static final class Triangle extends Polygon {}            // 끝 (final)
    static non-sealed class FreePolygon extends Polygon {}    // 다시 열기 (non-sealed)
    static class Star extends FreePolygon {}                  // non-sealed 아래는 누구나 상속 가능

    // ② default 없이 완전한 switch — 컴파일러가 세 경우를 다 확인
    static double area(Shape s) {
        return switch (s) {
            case Circle c  -> Math.PI * c.r() * c.r();
            case Square q  -> q.side() * q.side();
            case Polygon p -> -1;          // Polygon 쪽은 이 예제에선 계산 생략
        };
    }

    // ③ enum도 sealed 인터페이스를 구현할 수 있어요
    sealed interface Command permits Builtin, Custom {}
    enum Builtin implements Command { HELP, EXIT }
    record Custom(String name) implements Command {}

    static String run(Command c) {
        return switch (c) {
            case Builtin b when b == Builtin.EXIT -> "종료";
            case Builtin b -> "내장: " + b;
            case Custom(String name) -> "사용자 명령: " + name;
        };
    }

    public static void main(String[] args) {
        System.out.println("넓이: " + area(new Circle(1)) + ", " + area(new Square(2)));
        System.out.println(run(Builtin.HELP) + " / " + run(Builtin.EXIT) + " / " + run(new Custom("deploy")));

        // ④ 리플렉션으로 본 계층
        for (Class<?> c : List.of(Shape.class, Polygon.class, FreePolygon.class, Circle.class)) {
            System.out.printf("%-12s isSealed=%-5s permits=%s%n", c.getSimpleName(), c.isSealed(),
                c.getPermittedSubclasses() == null ? "null"
                    : Arrays.stream(c.getPermittedSubclasses()).map(Class::getSimpleName).toList());
        }
        System.out.println("Star의 부모 → " + Star.class.getSuperclass().getSimpleName());
    }
}
