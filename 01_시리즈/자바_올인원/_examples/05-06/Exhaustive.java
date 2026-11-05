/** 완전성 검사의 세부: 제네릭 sealed, enum switch 문 */
public class Exhaustive {
    // ① 제네릭 sealed: I<Integer>가 될 수 있는 건 B뿐이라 case 하나로 완전
    sealed interface I<T> permits A, B {}
    static final class A implements I<String> {}
    static final class B<T> implements I<T> {}

    static int f(I<Integer> i) {
        return switch (i) {
            case B<Integer> b -> 1;          // A는 I<String>이라 I<Integer>일 수 없음
        };
    }

    // ② enum + 옛 모양 switch 문: 완전하지 않아도 OK (호환성)
    enum Day { MON, TUE }
    static void old(Day d) {
        switch (d) { case MON -> System.out.println("  월요일"); }   // TUE는 그냥 지나감
    }
    // case null 이나 패턴을 하나라도 쓰면 "향상된 switch 문" → 완전해야 함
    // static void enhanced(Day d) { switch (d) { case null -> {} case MON -> {} } }  ← 컴파일 오류

    public static void main(String[] args) {
        System.out.println("① f(new B<>()) = " + f(new B<>()));
        System.out.println("② old(TUE):"); old(Day.TUE); System.out.println("  (출력 없음)");
    }
}
