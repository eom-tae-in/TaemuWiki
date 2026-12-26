package kit;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.FilterChainProxy;

/** 요청이 어느 보안 필터를 지났는지 차례로 적어요. 필터의 동작은 바꾸지 않아요. */
@Configuration(proxyBeanMethods = false)
public class Trace {
    public static final List<String> SEEN = Collections.synchronizedList(new ArrayList<>());
    /** 지금까지 적은 것을 돌려주고 비워요. */
    public static List<String> take() { synchronized (SEEN) { var all = List.copyOf(SEEN); SEEN.clear(); return all; } }

    @Bean static BeanPostProcessor watch() {
        return new BeanPostProcessor() {
            @Override public Object postProcessAfterInitialization(Object bean, String name) {
                if (bean instanceof FilterChainProxy p) p.setFilterChainDecorator(new FilterChainProxy.FilterChainDecorator() {
                    final FilterChainProxy.VirtualFilterChainDecorator plain = new FilterChainProxy.VirtualFilterChainDecorator();
                    @Override public FilterChain decorate(FilterChain original) { return plain.decorate(original); }
                    @Override public FilterChain decorate(FilterChain original, List<Filter> filters) {
                        FilterChain end = (q, r) -> { SEEN.add("컨트롤러 쪽으로"); original.doFilter(q, r); };
                        return plain.decorate(end, filters.stream().map(f -> (Filter) (q, r, next) -> { SEEN.add(f.getClass().getSimpleName()); f.doFilter(q, r, next); }).toList());
                    }
                });
                return bean;
            }
        };
    }
}
