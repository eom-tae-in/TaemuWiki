public class Quiz {
    static class Rare { static void go() { System.out.println("rare"); } }
    static class Common { static void go() { System.out.println("common"); } }

    public static void main(String[] args) {
        if (args.length > 5) Rare.go();
        Common.go();
    }
}
