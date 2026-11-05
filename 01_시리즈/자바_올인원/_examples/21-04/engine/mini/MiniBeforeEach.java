package mini;

import java.lang.annotation.*;

/** 테스트마다 먼저 실행 (Jupiter의 @BeforeEach 역할) */
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
public @interface MiniBeforeEach { }
