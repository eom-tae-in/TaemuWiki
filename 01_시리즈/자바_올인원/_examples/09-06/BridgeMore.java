import java.lang.annotation.*;
import java.lang.reflect.*;

/** 브리지 메서드 더 보기: 호출 지점의 서술자, 공변 반환 타입, 브리지에 복사되는 애너테이션 */
public class BridgeMore {
    @Retention(RetentionPolicy.RUNTIME) @interface Audit {}

    static class TrimBox extends Box<String> {
        @Audit @Override public void set(String v) { super.set(v.trim()); }   // set(Object) 브리지가 생긴다
    }
    static class Shape { Object copy() { return "도형"; } }
    static class Circle extends Shape { @Override String copy() { return "원"; } }   // 공변 반환 → Object copy() 브리지

    public static void main(String[] args) {
        // ① Box<String> 변수로 부르면 바이트코드는 Box.set(Object) → 브리지 → set(String)
        Box<String> b = new TrimBox();
        b.set("  자바  ");
        System.out.println("① [" + b.get() + "]");

        // ② 브리지에도 애너테이션이 복사된다(JDK 8부터) — 리플렉션으로 훑을 땐 isBridge()로 거른다
        for (Method m : TrimBox.class.getDeclaredMethods())
            System.out.println("② set(" + m.getParameterTypes()[0].getSimpleName() + ") bridge=" + m.isBridge()
                    + " @Audit=" + m.isAnnotationPresent(Audit.class));

        // ③ 제네릭이 없어도 공변 반환 타입이면 브리지가 생긴다
        for (Method m : Circle.class.getDeclaredMethods())
            System.out.println("③ " + m.getReturnType().getSimpleName() + " copy() bridge=" + m.isBridge());
        Shape s = new Circle();
        System.out.println("   Shape 변수로 copy() → " + s.copy());
    }
}
