/** 중첩 레코드 패턴의 진가: 수식 트리 단순화 */
public class Simplify {
    sealed interface Expr permits Num, Add, Mul, Neg {}
    record Num(int v) implements Expr { public String toString() { return String.valueOf(v); } }
    record Add(Expr l, Expr r) implements Expr { public String toString() { return "(" + l + " + " + r + ")"; } }
    record Mul(Expr l, Expr r) implements Expr { public String toString() { return l + " * " + r; } }
    record Neg(Expr e) implements Expr { public String toString() { return "-" + e; } }

    static Expr simplify(Expr e) {
        return switch (e) {
            case Add(Num(var a), Num(var b))          -> new Num(a + b);          // 상수끼리 더하기
            case Add(var x, Num(var z)) when z == 0   -> simplify(x);             // x + 0 = x
            case Add(Num(var z), var x) when z == 0   -> simplify(x);             // 0 + x = x
            case Mul(var x, Num(var o)) when o == 1   -> simplify(x);             // x * 1 = x
            case Mul(Num(var z), _) when z == 0       -> new Num(0);              // 0 * _ = 0
            case Mul(_, Num(var z)) when z == 0       -> new Num(0);              // _ * 0 = 0
            case Neg(Neg(var x))                      -> simplify(x);             // --x = x
            case Neg(Num(var n))                      -> new Num(-n);
            case Add(var l, var r)                    -> new Add(simplify(l), simplify(r));
            case Mul(var l, var r)                    -> new Mul(simplify(l), simplify(r));
            case Neg(var x)                           -> new Neg(simplify(x));
            case Num n                                -> n;
        };
    }

    static int eval(Expr e) {
        return switch (e) {
            case Num(var v)        -> v;
            case Add(var l, var r) -> eval(l) + eval(r);
            case Mul(var l, var r) -> eval(l) * eval(r);
            case Neg(var x)        -> -eval(x);
        };
    }

    public static void main(String[] args) {
        Expr x = new Add(new Mul(new Neg(new Neg(new Num(7))), new Num(1)), new Mul(new Num(0), new Num(99)));
        System.out.println("원래:   " + x + "  = " + eval(x));
        Expr once = simplify(x);
        System.out.println("한 번:  " + once);
        Expr twice = simplify(once);
        System.out.println("두 번:  " + twice + "  = " + eval(twice));
        System.out.println("상수:   " + simplify(new Add(new Num(2), new Num(3))));
    }
}
