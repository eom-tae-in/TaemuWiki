package mini;

import java.lang.annotation.*;

/** 테스트 메서드 표시 (Jupiter의 @Test 역할) */
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
public @interface MiniTest { }
