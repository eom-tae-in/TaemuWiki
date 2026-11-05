import java.lang.reflect.*;
import java.util.*;

/** 타입 소거: 실행 중에 남는 것과 사라지는 것 */
public class Erasure {
    static class Animal implements Comparable<Animal> {
        final int w; Animal(int w) { this.w = w; }
        public int compareTo(Animal o) { return Integer.compare(w, o.w); }   // 컴파일러가 compareTo(Object) 브리지를 만든다
    }
    static class StringBox extends Box<String> {
        @Override public void set(String v) { super.set(v.trim()); }         // set(Object) 브리지도 생긴다
    }
    static class Repo { List<String> names = new ArrayList<>(); Map<Long, List<Integer>> scores; List<String> find() { return names; } }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) throws Exception {
        // ① 실행 중에는 같은 클래스
        List<String> a = new ArrayList<>(); List<Integer> b = new ArrayList<>();
        System.out.println("① a.getClass() == b.getClass() ? " + (a.getClass() == b.getClass()) + " → " + a.getClass().getName());

        // ② 브리지 메서드
        for (Method m : Animal.class.getDeclaredMethods())
            System.out.println("② Animal." + m.getName() + "(" + m.getParameterTypes()[0].getSimpleName() + ") bridge=" + m.isBridge() + " synthetic=" + m.isSynthetic());
        for (Method m : StringBox.class.getDeclaredMethods())
            System.out.println("   StringBox." + m.getName() + "(" + m.getParameterTypes()[0].getSimpleName() + ") bridge=" + m.isBridge());

        // ③ 브리지 안에서 터지는 ClassCastException
        Comparable raw = new Animal(5);
        try { raw.compareTo("문자열"); }
        catch (ClassCastException e) { System.out.println("③ raw.compareTo(\"문자열\") → " + e.getMessage().replaceAll(" \\(.*", "") + " @ " + e.getStackTrace()[0]); }
        Box rawBox = new StringBox();
        try { rawBox.set(42); }
        catch (ClassCastException e) { System.out.println("   rawBox.set(42) → " + e.getMessage().replaceAll(" \\(.*", "") + " @ " + e.getStackTrace()[0]); }

        // ④ 선언에는 남는다(Signature 속성) — 리플렉션으로 읽기
        Field f = Repo.class.getDeclaredField("scores");
        System.out.println("④ 필드 scores: getType() = " + f.getType().getSimpleName() + ", getGenericType() = " + f.getGenericType());
        System.out.println("   find() 반환: " + Repo.class.getDeclaredMethod("find").getGenericReturnType()
                + ", StringBox의 부모: " + StringBox.class.getGenericSuperclass()
                + ", Box의 타입 매개변수: " + Arrays.toString(Box.class.getTypeParameters()));

        // ⑤ 객체는 모른다 — 익명 하위 클래스는 기억한다
        List<String> plain = new ArrayList<>();
        List<String> anon = new ArrayList<String>() {};
        System.out.println("⑤ new ArrayList<String>()의 부모 = " + plain.getClass().getGenericSuperclass()
                + "\n   new ArrayList<String>(){}의 부모 = " + anon.getClass().getGenericSuperclass());
    }
}
