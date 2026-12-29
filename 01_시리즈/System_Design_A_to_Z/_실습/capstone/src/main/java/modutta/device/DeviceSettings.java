package modutta.device;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("modutta.device")
public record DeviceSettings(String url, String secret, Duration sendEvery, boolean perRegion, Duration confirmWithin, Duration reviewAfter) {}
