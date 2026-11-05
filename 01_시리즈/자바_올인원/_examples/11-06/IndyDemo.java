import java.io.*;
import java.lang.invoke.SerializedLambda;
import java.lang.reflect.Method;
import java.util.function.*;

/** 11-06 람다의 내부 구현 — ①~⑥. 덤프: java -Djdk.invoke.LambdaMetafactory.dumpProxyClassFiles=true -cp out IndyDemo */
public class IndyDemo {
    static Supplier<String> site() { return () -> "같은 호출 지점"; }   // ④ 한 호출 지점을 여러 번 평가

    public static void main(String[] args) throws Exception {
        // ① 람다 객체의 클래스: 실행 중에 만든 숨은 클래스 (이 프로그램의 첫 람다라서 시간도 재요)
        int base = 10;
        long s0 = System.nanoTime();
        Function<Integer, Integer> add = x -> x + base;
        long s1 = System.nanoTime();
        Runnable anon = new Runnable() { public void run() {} };
        Class<?> lc = add.getClass(), ac = anon.getClass();
        System.out.println("① 람다 클래스 " + lc.getName() + " · hidden=" + lc.isHidden() + " · 인터페이스 " + lc.getInterfaces()[0].getSimpleName()
                + " / 익명 클래스 " + ac.getName() + " · hidden=" + ac.isHidden());

        // ② 숨은 클래스는 이름으로 찾을 수 없어요
        System.out.println("② Class.forName(람다 클래스 이름) → " + attempt(() -> Class.forName(lc.getName()))
                + " / Class.forName(익명 클래스 이름) → " + attempt(() -> Class.forName(ac.getName()).getSimpleName().isEmpty() ? "찾음(익명)" : "찾음"));

        // ③ 람다 객체 속: 캡처한 값은 final 필드
        StringBuilder fields = new StringBuilder();
        for (var f : lc.getDeclaredFields()) fields.append(f.getType().getSimpleName()).append(' ').append(f.getName()).append(java.lang.reflect.Modifier.isFinal(f.getModifiers()) ? "(final) " : " ");
        System.out.println("③ 람다 클래스의 필드 → " + fields.toString().trim() + " / add.apply(5)=" + add.apply(5));

        // ④ 처음 한 번은 비싸요: 람다 기반 시설 초기화 → 새 호출 지점 연결 → 그다음부터는 거의 공짜
        long[] t = new long[6];
        for (int i = 0; i < 6; i++) { long a = System.nanoTime(); site(); t[i] = System.nanoTime() - a; }
        System.out.printf("④ 프로그램의 첫 람다 %.1f ms · 새 호출 지점 첫 평가 %.2f ms · 같은 지점 2~6번째 %,d·%,d·%,d·%,d·%,d ns%n",
                (s1 - s0) / 1e6, t[0] / 1e6, t[1], t[2], t[3], t[4], t[5]);

        // ⑤ 람다 안에서 예외 → 스택 트레이스에는 lambda$ 메서드가 보이고, 숨은 클래스 프레임은 숨어요
        Function<String, Integer> parse = s -> Integer.parseInt(s);
        try { parse.apply("x"); }
        catch (NumberFormatException e) {
            StackTraceElement[] st = e.getStackTrace();
            StringBuilder sb = new StringBuilder();
            for (StackTraceElement el : st) if (el.getClassName().startsWith("IndyDemo")) sb.append(el.getClassName()).append('.').append(el.getMethodName()).append(" ← ");
            System.out.println("⑤ 스택(IndyDemo 쪽만) → " + sb.toString().replaceAll(" ← $", ""));
        }

        // ⑥ 직렬화 가능한 람다는 SerializedLambda로 바뀌어 저장돼요
        Supplier<String> ser = (Supplier<String> & Serializable) () -> "직렬화 람다 " + base;
        Method wr = ser.getClass().getDeclaredMethod("writeReplace");
        wr.setAccessible(true);
        SerializedLambda sl = (SerializedLambda) wr.invoke(ser);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(bos)) { oos.writeObject(ser); }
        Object back;
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bos.toByteArray()))) { back = ois.readObject(); }
        System.out.println("⑥ SerializedLambda: 구현 " + sl.getImplClass() + "." + sl.getImplMethodName() + " 캡처 " + sl.getCapturedArgCount() + "개(" + sl.getCapturedArg(0)
                + ") / 직렬화→역직렬화 후 get() → " + ((Supplier<?>) back).get() + " (" + bos.size() + "바이트)");
    }

    static String attempt(java.util.concurrent.Callable<?> c) {
        try { return String.valueOf(c.call()); }
        catch (Exception e) { return e.getClass().getSimpleName(); }
    }
}
