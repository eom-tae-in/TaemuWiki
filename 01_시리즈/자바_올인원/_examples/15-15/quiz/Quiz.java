public class Quiz {
    static class Parent {
        Parent() { System.out.print(describe() + " "); }
        String describe() { return "P"; }
    }

    static class Child extends Parent {
        final int n = 5;
        int m = 7;
        String s = "x";

        Child() {
            super();
            System.out.print(describe() + " ");
        }

        @Override String describe() { return n + "/" + m + "/" + s; }
    }

    public static void main(String[] args) {
        new Child();
        System.out.println(new Child().getClass().getSimpleName());
    }
}
