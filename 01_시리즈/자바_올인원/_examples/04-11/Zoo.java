import java.util.List;

/**
 * 04-11 실습 — 다형성: 업캐스팅, 동적 바인딩, 다운캐스팅, 오버로딩과의 차이
 *   java Zoo.java
 */
public class Zoo {
    static class Animal {
        String sound() { return "..."; }
        String intro() { return getClass().getSimpleName() + ": " + sound(); }   // 안에서 부른 sound()도 객체 기준
    }
    static class Dog extends Animal {
        @Override String sound() { return "멍멍"; }
        void fetch() { System.out.println("  공을 물어 옴"); }
    }
    static class Cat extends Animal {
        @Override String sound() { return "야옹"; }
    }
    static class Puppy extends Dog {
        @Override String sound() { return "깽깽"; }
    }

    static String feed(Animal a) { return "feed(Animal)"; }      // 오버로딩: 컴파일 때 결정
    static String feed(Dog d)    { return "feed(Dog)"; }

    public static void main(String[] args) {
        List<Animal> zoo = List.of(new Dog(), new Cat(), new Puppy(), new Animal());   // 업캐스팅(자동)
        for (Animal a : zoo) System.out.println("  " + a.intro());

        Animal a = new Dog();
        // a.fetch();                     // 컴파일 오류: 변수 타입 Animal에는 fetch()가 없음
        if (a instanceof Dog d) d.fetch();   // 확인 + 다운캐스팅 (패턴 매칭, 16+)

        Animal c = new Cat();
        try {
            Dog wrong = (Dog) c;          // 컴파일은 됨, 실행 중 검사에서 실패
        } catch (ClassCastException e) {
            System.out.println("  (Dog) 고양이 → " + e.getMessage());
        }

        System.out.println("  feed(a) with Animal a = new Dog() → " + feed(a) + "   ← 오버로딩은 변수 타입으로!");
        System.out.println("  feed((Dog) a)                    → " + feed((Dog) a));
    }
}
