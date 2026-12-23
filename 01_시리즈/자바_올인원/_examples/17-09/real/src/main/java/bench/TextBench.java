package bench;

import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

/** ⑩ 예측해 보기의 "format보다 StringBuilder가 40배 빠르다"를 제대로 재기 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@Warmup(iterations = 5, time = 300, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 5, time = 300, timeUnit = TimeUnit.MILLISECONDS)
@Fork(2)
@State(Scope.Thread)
public class TextBench {
    @Param({"7", "1234567"}) int i;

    @Benchmark public String format()    { return String.format("%d-%d", i, i + 1); }
    @Benchmark public String formatted() { return "%d-%d".formatted(i, i + 1); }
    @Benchmark public String builder()   { return new StringBuilder().append(i).append('-').append(i + 1).toString(); }
    @Benchmark public String concat()    { return i + "-" + (i + 1); }
}
