public class MoreSpecific {
    public static void main(String[] args) { System.out.println(new C().hi()); }
}
interface A { default String hi() { return "A"; } }
interface B extends A { default String hi() { return "B"; } }
class C implements A, B { }
