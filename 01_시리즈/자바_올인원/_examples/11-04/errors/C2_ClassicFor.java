import java.util.*;
class C2_ClassicFor { void m(List<Runnable> rs) { for (int i = 0; i < 3; i++) rs.add(() -> System.out.print(i)); } }
