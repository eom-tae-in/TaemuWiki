package mini;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 연습용 애너테이션 모음(스프링의 이름을 흉내만 냈어요). 각 애너테이션은 아래 중첩 타입이에요. */
public final class Annotations {
    private Annotations() { }

    /** 스캔 대상 빈. */
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) public @interface Component { }
    /** @Bean 메서드를 가진 설정 클래스. */
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) public @interface Configuration { }
    /** 설정 클래스의 빈 팩터리 메서드. */
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Bean { }
    /** 같은 타입 후보가 여럿일 때 이 빈을 고름. */
    @Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD}) public @interface Primary { }
    /** 프로토타입이면 요청할 때마다 새 객체. */
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) public @interface Prototype { }
    /** ${키:기본값} 형식의 설정 값 주입. */
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.PARAMETER) public @interface Value { String value(); }
    /** 메서드를 트랜잭션 프록시로 감쌈(로그만 남겨요). */
    @Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Transactional { }
    /** 클래스 경로에 이 클래스가 있을 때만. */
    @Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD}) public @interface ConditionalOnClass { String[] value(); }
    /** 이 타입의 빈이 아직 없을 때만. */
    @Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD}) public @interface ConditionalOnMissingBean { Class<?>[] value(); }
    /** 설정 값이 havingValue와 같을 때만(없으면 matchIfMissing). */
    @Retention(RetentionPolicy.RUNTIME) @Target({ElementType.TYPE, ElementType.METHOD})
    public @interface ConditionalOnProperty { String name(); String havingValue() default "true"; boolean matchIfMissing() default false; }
}
