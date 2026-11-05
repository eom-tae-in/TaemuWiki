import jdk.internal.misc.Unsafe;

/**
 * 04-09 🔬 — 자식 객체 안에 부모 몫이 먼저 놓인다 (⚙️ HotSpot, 관찰만)
 *   javac --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -d out SubLayout.java
 *   java  --add-exports java.base/jdk.internal.misc=ALL-UNNAMED -cp out SubLayout
 */
public class SubLayout {
    static class Animal { private String name; protected int energy; }
    static class Dog extends Animal { private String breed; private int age; }

    public static void main(String[] args) throws Exception {
        Unsafe u = Unsafe.getUnsafe();
        System.out.println("Animal.name   @" + u.objectFieldOffset(Animal.class.getDeclaredField("name")));
        System.out.println("Animal.energy @" + u.objectFieldOffset(Animal.class.getDeclaredField("energy")));
        System.out.println("Dog.breed     @" + u.objectFieldOffset(Dog.class.getDeclaredField("breed")));
        System.out.println("Dog.age       @" + u.objectFieldOffset(Dog.class.getDeclaredField("age")));
    }
}
