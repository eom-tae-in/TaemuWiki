/**
 * 04-09 실습 — 상속, super, 생성자 연쇄, Object까지 올라가기
 *   java Inherit.java
 */
public class Inherit {
    static class Animal {
        private final String name;               // private: 물려주지만 자식이 직접 못 만짐
        protected int energy = 10;
        Animal(String name) {                    // 기본 생성자 없음!
            this.name = name;
            System.out.println("  Animal 생성자: " + name);
        }
        String name() { return name; }
        void eat() { energy += 5; System.out.println("  " + name + " 먹는 중 → 에너지 " + energy); }
        String describe() { return "동물 " + name; }
    }

    static class Dog extends Animal {
        private final String breed;
        Dog(String name, String breed) {
            super(name);                         // 부모 몫 초기화 (빼면 컴파일 오류)
            this.breed = breed;
            System.out.println("  Dog 생성자: " + breed);
        }
        void bark() { System.out.println("  " + name() + ": 멍!"); }   // name 필드 대신 name()으로
        @Override String describe() {
            return super.describe() + " (견종: " + breed + ")";        // 부모 버전 + 내 정보
        }
    }

    public static void main(String[] args) {
        System.out.println("new Dog(\"바둑이\", \"진돗개\")");
        Dog d = new Dog("바둑이", "진돗개");
        d.eat();                                 // 물려받은 메서드
        d.bark();                                // 내 메서드
        System.out.println("  describe() → " + d.describe());

        System.out.print("상속 사슬: ");
        for (Class<?> c = d.getClass(); c != null; c = c.getSuperclass())
            System.out.print(c.getSimpleName() + (c.getSuperclass() != null ? " → " : "\n"));
        System.out.println("Dog도 Animal이다? " + (d instanceof Animal) + ", Object다? " + (d instanceof Object));
    }
}
