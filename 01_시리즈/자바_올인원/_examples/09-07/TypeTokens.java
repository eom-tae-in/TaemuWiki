import java.lang.reflect.*;
import java.util.*;

/** 타입 토큰(Class<T>)과 슈퍼 타입 토큰(익명 하위 클래스로 Signature 남기기) */
public class TypeTokens {
    // ① 타입 토큰: Class<T>를 키로 쓰는 타입 안전 이종 컨테이너 (Effective Java 아이템 33)
    static class Favorites {
        private final Map<Class<?>, Object> map = new HashMap<>();
        <T> void put(Class<T> type, T value) { map.put(Objects.requireNonNull(type), type.cast(value)); }
        <T> T get(Class<T> type) { return type.cast(map.get(type)); }
    }

    // ② 슈퍼 타입 토큰: abstract라서 반드시 익명 하위 클래스 { }로 만들어야 한다
    static abstract class TypeRef<T> {
        final Type type;
        protected TypeRef() {
            Type sup = getClass().getGenericSuperclass();                 // 예: TypeRef<List<String>>
            if (!(sup instanceof ParameterizedType p))
                throw new IllegalStateException("타입 인자 없이 만들었어요: " + sup);
            type = p.getActualTypeArguments()[0];
        }
    }

    static <T> Type tokenInsideGenericMethod() { return new TypeRef<List<T>>() {}.type; }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void main(String[] args) {
        Favorites f = new Favorites();
        f.put(String.class, "자바");
        f.put(Integer.class, 25);
        String s = f.get(String.class);
        int n = f.get(Integer.class);
        System.out.println("① Favorites → " + s + ", " + n + "  (List<String>.class는 문법에 없어요: 쓸 수 있는 건 List.class뿐)");

        Type t1 = new TypeRef<List<String>>() {}.type;
        Type t2 = new TypeRef<Map<String, List<Integer>>>() {}.type;
        System.out.println("② " + t1 + "  /  " + t2);
        ParameterizedType p = (ParameterizedType) t2;
        System.out.println("   raw = " + p.getRawType() + ", 인자 = " + Arrays.toString(p.getActualTypeArguments()));

        System.out.println("③ 제네릭 메서드 안에서 만들면 → " + tokenInsideGenericMethod() + "  (T는 TypeVariable로 남아요)");

        try {
            new TypeRef() {};
        } catch (IllegalStateException e) {
            System.out.println("④ raw로 new TypeRef(){} → " + e.getMessage());
        }
    }
}
