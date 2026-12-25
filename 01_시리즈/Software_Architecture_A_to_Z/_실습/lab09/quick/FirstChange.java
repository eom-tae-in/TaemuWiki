import java.time.Instant;
import java.util.function.ToIntFunction;

public class FirstChange {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    record Returned(String rental, Instant at) { }

    static int oldHandler(Instant processedAt) {
        return processedAt.isBefore(CUT) ? 200 : 300;
    }

    static int award(Returned event, ToIntFunction<Instant> policy) {
        return policy.applyAsInt(event.at());
    }

    public static void main(String[] args) {
        var early = new Returned("R1", CUT.minusMillis(1));
        var onTime = new Returned("R2", CUT);
        ToIntFunction<Instant> published = at -> at.isBefore(CUT) ? 200 : 300;
        ToIntFunction<Instant> alternative = at -> at.isBefore(CUT) ? 200 : 350;
        int wrong = oldHandler(CUT.plusSeconds(60));
        int correct = award(early, published);
        int now = award(onTime, published);
        int proposed = award(onTime, alternative);
        if (wrong != 300 || correct != 200 || now != 300 || proposed != 350)
            throw new AssertionError("check the policy boundary");
        System.out.printf("late R1: processed=%d returned=%d%n", wrong, correct);
        System.out.printf("at cutoff R2: published=%d alternative=%d%n", now, proposed);
    }
}
