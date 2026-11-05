public class Quiz {
    static class Base {
        Base() { describe(); }                       // 생성자에서 재정의 가능한 메서드 호출
        void describe() { System.out.print("base "); }
    }
    static class Child extends Base {
        final String name;
        Child() { super(); name = "child"; }
        @Override void describe() { System.out.print(name + " "); }
    }
    static class Child25 extends Base {
        final String name;
        Child25() { name = "child"; super(); }       // JDK 25: super() 앞에서 필드 대입 (JEP 513)
        @Override void describe() { System.out.print(name + " "); }
    }

    public static void main(String[] args) {
        new Child().describe();
        System.out.println();
        new Child25().describe();
        System.out.println();
    }
}
