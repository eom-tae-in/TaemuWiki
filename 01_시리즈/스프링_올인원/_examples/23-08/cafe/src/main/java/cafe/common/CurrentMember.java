package cafe.common;

import io.swagger.v3.oas.annotations.Parameter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

/** 지금 요청한 사람의 회원 번호(Long). 요청 본문이 아니라 토큰에서 와요. */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@AuthenticationPrincipal(expression = "T(Long).valueOf(subject)")
@Parameter(hidden = true)
public @interface CurrentMember {
}
