package peek;

import java.lang.reflect.Field;

/** String의 private 필드 value를 열어 보려는 프로그램 — 매니페스트 Add-Opens 실험용 */
public class Peek {
    public static void main(String[] args) throws Exception {
        Field f = String.class.getDeclaredField("value");
        try { f.setAccessible(true); System.out.println("String.value 열림 · 길이 " + ((byte[]) f.get("hello")).length); }
        catch (RuntimeException e) { System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage().replaceAll("@[0-9a-f]+", "@…")); }
    }
}
