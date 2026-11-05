public class Quiz {
    sealed interface Shape permits Circle, Square, Rect { }
    record Circle(double r) implements Shape { }
    record Square(double side) implements Shape { }
    record Rect(double w, double h) implements Shape { }

    static String describe(Shape s) {
        return switch (s) {
            case Circle c when c.r() == 0 -> "점";
            case Circle c -> "원";
            case Rect(double w, double h) when w == h -> "정사각 직사각형";
            case Rect r -> "직사각형";
            case Square q -> "정사각형";
        };
    }

    public static void main(String[] args) {
        System.out.println(describe(new Circle(0)) + " " + describe(new Rect(2, 2)) + " " + describe(new Square(1)));
        try {
            describe(null);
        } catch (NullPointerException e) {
            System.out.println("NPE");
        }
        Runnable lambda = () -> { };
        Runnable anon = new Runnable() {
            public void run() { }
        };
        System.out.println(lambda.getClass().isHidden() + " " + anon.getClass().isHidden() + " " + anon.getClass().getName());
    }
}
