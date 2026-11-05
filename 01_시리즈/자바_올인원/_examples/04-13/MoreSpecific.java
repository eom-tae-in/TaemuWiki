interface A { default String hi() { return "A"; } }
interface B extends A { default String hi() { return "B"; } }
class C implements A, B { }
public class M { public static void main(String[] x) { System.out.println(new C().hi()); } }
