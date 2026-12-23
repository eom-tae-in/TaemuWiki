package cafe.discount;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("cafe.discount")
public record DiscountProperties(@DefaultValue("fixed") Type policy,
                                 @DefaultValue("10") @Min(1) @Max(50) int ratePercent) {

    public enum Type { FIXED, RATE }
}
