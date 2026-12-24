package chat;

import bangeum.AgoFormat;
import bangeum.AgoStyle;
import java.time.Duration;
import java.time.Instant;

public final class JavaRoom {
    // region java
    private static final AgoFormat BADGE = AgoFormat.builder()
            .style(AgoStyle.SHORT)
            .justNow(Duration.ofSeconds(30))
            .build();

    public static String badge(Instant sentAt, Instant now) {
        return BADGE.format(Duration.between(sentAt, now));
    }
    // endregion

    private JavaRoom() {}
}
