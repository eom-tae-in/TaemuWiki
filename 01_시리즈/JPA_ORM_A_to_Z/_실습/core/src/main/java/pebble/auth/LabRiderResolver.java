package pebble.auth;

import java.util.Map;

import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.server.ResponseStatusException;

/**
 * 실습용 가짜 로그인이에요. X-Lab-Rider 머리글을 그대로 믿기 때문에 실제 서비스에 쓰면 안 돼요.
 * 진짜 서비스라면 이 자리에 Spring Security가 검증한 사용자 정보가 들어와요.
 */
@Component
public class LabRiderResolver implements HandlerMethodArgumentResolver {

    private static final Map<String, Rider> RIDERS = Map.of(
            "U1", new Rider("U1", "A"), "U2", new Rider("U2", "A"), "U9", new Rider("U9", "B"));

    @Override public boolean supportsParameter(MethodParameter parameter) { return parameter.getParameterType() == Rider.class; }

    @Override public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer container,
                                            NativeWebRequest request, WebDataBinderFactory binders) {
        String id = request.getHeader("X-Lab-Rider");
        Rider rider = id == null ? null : RIDERS.get(id);
        if (rider == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return rider;
    }
}
