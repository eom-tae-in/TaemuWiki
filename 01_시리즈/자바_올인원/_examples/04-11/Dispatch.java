/**
 * 04-11 🔬 — 호출 지점이 보는 타입 수(1·2·4)에 따라 달라지는 가상 호출 비용 (⚙️ HotSpot C2)
 *   javac -d out Dispatch.java && java -cp out Dispatch
 *   인라이닝 결정 보기:
 *   java -XX:+UnlockDiagnosticVMOptions -XX:+PrintInlining -cp out Dispatch | grep "Shape::area"
 *   (JMH 없이 잰 대략값이에요. 숫자보다 "차이의 방향"을 보세요.)
 */
public class Dispatch {
    interface Shape { double area(); }
    record Sq(double s) implements Shape { public double area() { return s * s; } }
    record Ci(double r) implements Shape { public double area() { return 3.14159 * r * r; } }
    record Tr(double b, double h) implements Shape { public double area() { return b * h / 2; } }
    record Re(double w, double h) implements Shape { public double area() { return w * h; } }

    static Shape[] make(int kinds, int n) {
        Shape[] a = new Shape[n];
        for (int i = 0; i < n; i++) {
            a[i] = switch (i % kinds) {
                case 0 -> new Sq(i % 7);
                case 1 -> new Ci(i % 5);
                case 2 -> new Tr(i % 3, 2);
                default -> new Re(i % 4, 3);
            };
        }
        return a;
    }
    // 호출 지점(call site)을 일부러 셋으로 나눠 프로파일이 섞이지 않게
    static double sum1(Shape[] a) { double t = 0; for (Shape s : a) t += s.area(); return t; }
    static double sum2(Shape[] a) { double t = 0; for (Shape s : a) t += s.area(); return t; }
    static double sum4(Shape[] a) { double t = 0; for (Shape s : a) t += s.area(); return t; }

    public static void main(String[] args) {
        int n = 1_000_000;
        Shape[] one = make(1, n), two = make(2, n), four = make(4, n);
        double sink = 0;
        for (int w = 0; w < 200; w++) { sink += sum1(one) + sum2(two) + sum4(four); }   // 워밍업(JIT 컴파일)
        long t1 = 0, t2 = 0, t4 = 0;
        for (int r = 0; r < 50; r++) {
            long s = System.nanoTime(); sink += sum1(one);  t1 += System.nanoTime() - s;
            s = System.nanoTime();      sink += sum2(two);  t2 += System.nanoTime() - s;
            s = System.nanoTime();      sink += sum4(four); t4 += System.nanoTime() - s;
        }
        System.out.printf("타입 1종(monomorphic) : 호출당 %.2f ns%n", t1 / 50.0 / n);
        System.out.printf("타입 2종(bimorphic)   : 호출당 %.2f ns%n", t2 / 50.0 / n);
        System.out.printf("타입 4종(megamorphic) : 호출당 %.2f ns%n", t4 / 50.0 / n);
        System.out.println(sink > 0 ? "" : "?");
    }
}
