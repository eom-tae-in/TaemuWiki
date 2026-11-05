// @Target에 없는 곳에 붙이면
import java.lang.annotation.*;
@Target(ElementType.METHOD) @interface OnlyMethod {}
@OnlyMethod class R3 {}
