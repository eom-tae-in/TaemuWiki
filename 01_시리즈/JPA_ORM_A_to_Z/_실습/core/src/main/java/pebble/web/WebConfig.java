package pebble.web;

import java.util.List;

import pebble.auth.LabRiderResolver;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
class WebConfig implements WebMvcConfigurer {

    private final LabRiderResolver riders;

    WebConfig(LabRiderResolver riders) { this.riders = riders; }

    @Override public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) { resolvers.add(riders); }
}
