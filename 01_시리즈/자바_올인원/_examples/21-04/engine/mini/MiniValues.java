package mini;

import java.lang.annotation.*;

/** 값마다 따로 실행하는 파라미터화 테스트 (Jupiter의 @ParameterizedTest + @ValueSource 역할) */
@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD)
public @interface MiniValues { int[] value(); }
