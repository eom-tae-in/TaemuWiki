public class Main {
    static String describe(Shape s) {
        return switch (s) {                 // default 없음: Circle, Square로 완전하다고 컴파일됨
            case Circle c -> "원 r=" + c.r();
            case Square q -> "정사각형 " + q.side();
        };
    }
    public static void main(String[] args) throws Exception {
        System.out.println(describe(new Circle(1)));
        if (args.length > 0) {              // 나중에 추가된 클래스를 이름으로 불러와 넘겨 봄
            Shape s = (Shape) Class.forName(args[0]).getDeclaredConstructor(double.class).newInstance(3.0);
            System.out.println(describe(s));
        }
    }
}
