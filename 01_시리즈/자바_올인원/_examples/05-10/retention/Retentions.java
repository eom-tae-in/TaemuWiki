import java.lang.annotation.*;
import java.lang.reflect.*;
import java.util.*;

/** 보존 정책(Retention)에 따라 어노테이션이 어디까지 살아남는가 */
public class Retentions {
    @Retention(RetentionPolicy.SOURCE)  @interface OnlySource {}
    @Retention(RetentionPolicy.CLASS)   @interface InClassFile {}     // ← @Retention을 안 쓰면 이게 기본
    @Retention(RetentionPolicy.RUNTIME) @interface AtRuntime {}
    @interface NoRetention {}                                        // 기본값 = CLASS

    static class Target {
        @OnlySource @InClassFile @AtRuntime @NoRetention
        void work() {}
    }

    // 레코드 컴포넌트의 어노테이션은 @Target이 허락하는 곳으로 "퍼져요"
    @Retention(RetentionPolicy.RUNTIME) @java.lang.annotation.Target({ElementType.FIELD, ElementType.METHOD})
    @interface Mark {}
    record Money(@Mark long amount) {}

    public static void main(String[] args) throws Exception {
        Method m = Target.class.getDeclaredMethod("work");
        System.out.println("리플렉션으로 보이는 것: " + Arrays.stream(m.getAnnotations()).map(a -> a.annotationType().getSimpleName()).toList());

        System.out.println("record 필드 amount      @Mark? " + Money.class.getDeclaredField("amount").isAnnotationPresent(Mark.class));
        System.out.println("record 접근자 amount()  @Mark? " + Money.class.getDeclaredMethod("amount").isAnnotationPresent(Mark.class));
        System.out.println("record 생성자 매개변수  @Mark? " + Money.class.getDeclaredConstructor(long.class).getParameters()[0].isAnnotationPresent(Mark.class)
                           + "  (Target에 PARAMETER가 없어서)");
        System.out.println("record 컴포넌트         @Mark? " + Money.class.getRecordComponents()[0].isAnnotationPresent(Mark.class));
    }
}
