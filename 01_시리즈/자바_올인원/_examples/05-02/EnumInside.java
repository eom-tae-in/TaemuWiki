import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.EnumSet;

/**
 * 05-02 🔬 — EnumSet의 정체는 비트 하나씩, 상수가 64개를 넘으면 Jumbo, enum 싱글톤은 리플렉션도 막음
 *   java --add-opens java.base/java.util=ALL-UNNAMED EnumInside.java
 */
public class EnumInside {
    enum Day { MON, TUE, WED, THU, FRI, SAT, SUN }
    enum Big { C0, C1, C2, C3, C4, C5, C6, C7, C8, C9, C10, C11, C12, C13, C14, C15, C16, C17, C18, C19,
               C20, C21, C22, C23, C24, C25, C26, C27, C28, C29, C30, C31, C32, C33, C34, C35, C36, C37, C38, C39,
               C40, C41, C42, C43, C44, C45, C46, C47, C48, C49, C50, C51, C52, C53, C54, C55, C56, C57, C58, C59,
               C60, C61, C62, C63, C64 }                     // 65개
    enum Registry { INSTANCE; int hits; void hit() { hits++; } }   // enum 싱글톤

    public static void main(String[] args) throws Exception {
        EnumSet<Day> s = EnumSet.of(Day.MON, Day.WED, Day.SUN);
        Field f = s.getClass().getDeclaredField("elements");
        f.setAccessible(true);
        long bits = (long) f.get(s);
        System.out.println("EnumSet " + s + " 의 내부 long = " + Long.toBinaryString(bits) + "  (오른쪽부터 MON=비트0)");
        System.out.println("Big(65개) EnumSet 클래스 = " + EnumSet.noneOf(Big.class).getClass().getSimpleName());

        Registry.INSTANCE.hit(); Registry.INSTANCE.hit();
        System.out.println("Registry.INSTANCE.hits = " + Registry.INSTANCE.hits);
        Constructor<?> c = Registry.class.getDeclaredConstructors()[0];
        c.setAccessible(true);
        try { c.newInstance("INSTANCE2", 1); }
        catch (IllegalArgumentException e) { System.out.println("리플렉션으로 enum 생성 → " + e.getMessage()); }
    }
}
